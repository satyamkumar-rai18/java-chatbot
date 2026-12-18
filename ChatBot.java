import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Chatbot engine. Every message goes through two layers:
 *
 *  1. Rule-based layer   - regex intents (greetings, thanks, time, date, math, "my name is", teach ...)
 *  2. Machine-learning-style layer - FAQ retrieval using TF-IDF vectors + cosine similarity.
 *     The bot is "trained" from faq.txt and can also learn new Q&A pairs at run time.
 */
public class ChatBot {

    /** One trained question/answer pair. */
    private static class FaqEntry {
        final String question;
        final String answer;
        final List<String> tokens;
        Map<String, Double> vector = new HashMap<String, Double>();

        FaqEntry(String question, String answer) {
            this.question = question;
            this.answer = answer;
            this.tokens = NLPProcessor.preprocess(question);
        }
    }

    private static final double CONFIDENT = 0.50;  // answer directly
    private static final double UNSURE = 0.25;     // answer with a disclaimer

    private final List<FaqEntry> faqs = new ArrayList<FaqEntry>();
    private final Map<String, Integer> docFreq = new HashMap<String, Integer>();
    private final Set<String> vocabulary = new HashSet<String>();
    private final Path faqFile;
    private final Random random = new Random();
    private String userName = null;

    // ---------- rule-based patterns ----------
    private static final Pattern TEACH = Pattern.compile("^teach\\s*:\\s*(.+?)\\s*=\\s*(.+)$", Pattern.CASE_INSENSITIVE);
    private static final Pattern NAME = Pattern.compile("^(?:my name is|call me)\\s+([a-z][a-z .'-]{0,30})$");
    private static final Pattern GREETING = Pattern.compile(
            "^(hi+|hello+|hey+|howdy|greetings|good (morning|afternoon|evening))( there| bot| smartassist)?$");
    private static final Pattern HOW_ARE_YOU = Pattern.compile("^(how are you( doing)?|how'?s it going|how do you do)$");
    private static final Pattern BYE = Pattern.compile("^(bye|goodbye|see you|see ya|quit|exit|good night)\\b.*");
    private static final Pattern THANKS = Pattern.compile("^(thanks|thank you|thx|ty|thank u)\\b.*");
    private static final Pattern WHO = Pattern.compile(".*(what'?s your name|what is your name|who are you|are you a (bot|robot|human)).*");
    private static final Pattern TIME = Pattern.compile(".*(what time is it|current time|time now|what'?s the time|what is the time).*");
    private static final Pattern DATE = Pattern.compile(".*(today'?s date|what'?s the date|what is the date|what day is it|what day is today|current date).*");
    private static final Pattern HELP = Pattern.compile("^(help|menu|what can you do|\\?)$");
    private static final Pattern JOKE = Pattern.compile(".*\\b(joke|make me laugh)\\b.*");
    private static final Pattern MATH = Pattern.compile(
            "^(?:calc(?:ulate)?:?\\s*|what is\\s*|what'?s\\s*)?(-?\\d+(?:\\.\\d+)?)\\s*([+\\-*/x\u00d7\u00f7])\\s*(-?\\d+(?:\\.\\d+)?)$");

    private static final String[] JOKES = {
            "Why do programmers prefer dark mode? Because light attracts bugs!",
            "I would tell you a UDP joke, but you might not get it.",
            "There are 10 kinds of people: those who understand binary and those who don't.",
            "A SQL query walks into a bar, goes up to two tables and asks: 'Can I join you?'"
    };

    public ChatBot(Path faqFile) throws IOException {
        this.faqFile = faqFile;
        loadFaq();
    }

    // =====================================================================
    //  TRAINING
    // =====================================================================

    /** Reads "question | answer" lines from the FAQ file and builds the TF-IDF index. */
    private void loadFaq() throws IOException {
        List<String> lines = Files.readAllLines(faqFile, StandardCharsets.UTF_8);
        for (String line : lines) {
            line = line.trim();
            if (line.isEmpty() || line.startsWith("#")) {
                continue;
            }
            int bar = line.indexOf('|');
            if (bar < 1) {
                continue;
            }
            String q = line.substring(0, bar).trim();
            String a = line.substring(bar + 1).trim().replace("\\n", "\n");
            if (!q.isEmpty() && !a.isEmpty()) {
                faqs.add(new FaqEntry(q, a));
            }
        }
        rebuildIndex();
    }

    /** Computes document frequencies, the vocabulary, and a TF-IDF vector for each FAQ question. */
    private void rebuildIndex() {
        docFreq.clear();
        vocabulary.clear();
        for (FaqEntry e : faqs) {
            for (String term : new HashSet<String>(e.tokens)) {
                Integer old = docFreq.get(term);
                docFreq.put(term, old == null ? 1 : old + 1);
            }
            vocabulary.addAll(e.tokens);
        }
        for (FaqEntry e : faqs) {
            e.vector = vectorize(e.tokens);
        }
    }

    private double idf(String term) {
        Integer df = docFreq.get(term);
        if (df == null) {
            return 0.0; // unknown word: contributes nothing
        }
        return Math.log((faqs.size() + 1.0) / (df + 1.0)) + 1.0;
    }

    /** Turns a list of tokens into an L2-normalised TF-IDF vector. */
    private Map<String, Double> vectorize(List<String> tokens) {
        Map<String, Double> vec = new HashMap<String, Double>();
        for (String t : tokens) {
            double w = idf(t);
            if (w > 0) {
                Double old = vec.get(t);
                vec.put(t, (old == null ? 0.0 : old) + w);
            }
        }
        double norm = 0;
        for (double v : vec.values()) {
            norm += v * v;
        }
        norm = Math.sqrt(norm);
        if (norm > 0) {
            for (Map.Entry<String, Double> en : vec.entrySet()) {
                en.setValue(en.getValue() / norm);
            }
        }
        return vec;
    }

    private static double cosine(Map<String, Double> a, Map<String, Double> b) {
        double dot = 0;
        for (Map.Entry<String, Double> en : a.entrySet()) {
            Double other = b.get(en.getKey());
            if (other != null) {
                dot += en.getValue() * other;
            }
        }
        return dot; // vectors are already normalised
    }

    /** Teach the bot a new Q&A pair at run time (and save it to the FAQ file). */
    private synchronized void learn(String question, String answer) {
        question = question.replace("|", "/");
        faqs.add(new FaqEntry(question, answer));
        rebuildIndex();
        try {
            String line = System.lineSeparator() + question + " | " + answer.replace("\n", "\\n");
            Files.write(faqFile, line.getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
        } catch (IOException ignored) {
            // learning still works for this session even if the file cannot be written
        }
    }

    // =====================================================================
    //  REPLYING
    // =====================================================================

    public synchronized String reply(String input) {
        String text = input == null ? "" : input.trim();
        if (text.isEmpty()) {
            return "Please type something and I'll do my best to help.";
        }

        String ruleAnswer = applyRules(text);
        if (ruleAnswer != null) {
            return ruleAnswer;
        }
        return answerFromFaq(text);
    }

    private String answerFromFaq(String text) {
        List<String> tokens = correctSpelling(NLPProcessor.preprocess(text));
        Map<String, Double> queryVec = vectorize(tokens);
        if (queryVec.isEmpty()) {
            return fallback();
        }

        FaqEntry best = null;
        double bestScore = 0;
        for (FaqEntry e : faqs) {
            double score = cosine(queryVec, e.vector);
            if (score > bestScore) {
                bestScore = score;
                best = e;
            }
        }
        if (best != null && bestScore >= CONFIDENT) {
            return best.answer;
        }
        if (best != null && bestScore >= UNSURE) {
            return "I'm not completely sure, but this might help:\n" + best.answer
                    + "\n\n(If that's not what you meant, try rephrasing your question.)";
        }
        return fallback();
    }

    /** Replace unknown words with the closest known word (typo tolerance). */
    private List<String> correctSpelling(List<String> tokens) {
        List<String> fixed = new ArrayList<String>();
        for (String t : tokens) {
            if (vocabulary.contains(t) || t.length() < 4) {
                fixed.add(t);
                continue;
            }
            int allowed = t.length() >= 8 ? 2 : 1;
            String closest = t;
            int bestDist = allowed + 1;
            for (String v : vocabulary) {
                if (Math.abs(v.length() - t.length()) > allowed) {
                    continue;
                }
                int d = NLPProcessor.editDistance(t, v);
                if (d < bestDist) {
                    bestDist = d;
                    closest = v;
                }
            }
            fixed.add(closest);
        }
        return fixed;
    }

    private String fallback() {
        return "Sorry, I don't know the answer to that yet. Try rephrasing, type 'help', "
                + "or teach me like this:\n   teach: your question = the answer";
    }

    // =====================================================================
    //  RULE-BASED INTENTS
    // =====================================================================

    private String applyRules(String text) {
        String low = text.toLowerCase(Locale.ROOT).trim().replaceAll("[!?.]+$", "").trim();

        Matcher m = TEACH.matcher(text);
        if (m.matches()) {
            learn(m.group(1).trim(), m.group(2).trim());
            return "Thanks! I've learned that. Ask me \"" + m.group(1).trim() + "\" and I'll remember the answer.";
        }

        m = NAME.matcher(low);
        if (m.matches()) {
            String n = m.group(1).trim();
            userName = Character.toUpperCase(n.charAt(0)) + n.substring(1);
            return "Nice to meet you, " + userName + "! How can I help you today?";
        }

        if (GREETING.matcher(low).matches()) {
            String[] options = {"Hello", "Hi", "Hey"};
            return options[random.nextInt(options.length)] + (userName != null ? " " + userName : "")
                    + "! I'm SmartAssist. How can I help you?";
        }
        if (HOW_ARE_YOU.matcher(low).matches()) {
            return "I'm just a program, but I'm running perfectly! How can I help you?";
        }
        if (BYE.matcher(low).matches()) {
            return "Goodbye" + (userName != null ? ", " + userName : "") + "! Have a great day.";
        }
        if (THANKS.matcher(low).matches()) {
            return "You're welcome! Anything else I can help with?";
        }
        if (WHO.matcher(low).matches()) {
            return "I'm SmartAssist, a Java chatbot that uses NLP (TF-IDF + rules) to answer your questions.";
        }
        if (TIME.matcher(low).matches()) {
            return "The current time is " + LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a")) + ".";
        }
        if (DATE.matcher(low).matches()) {
            return "Today is " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy")) + ".";
        }
        if (HELP.matcher(low).matches()) {
            return "I can help with:\n"
                    + " - Questions about orders, shipping, returns, payments, accounts and support\n"
                    + " - Time, date and simple maths (e.g. 12 * 7)\n"
                    + " - Tell me your name: \"my name is Asha\"\n"
                    + " - Train me: \"teach: question = answer\"";
        }
        if (JOKE.matcher(low).matches()) {
            return JOKES[random.nextInt(JOKES.length)];
        }

        m = MATH.matcher(low);
        if (m.matches()) {
            return calculate(Double.parseDouble(m.group(1)), m.group(2).charAt(0), Double.parseDouble(m.group(3)));
        }
        return null; // no rule matched -> use FAQ matching
    }

    private String calculate(double a, char op, double b) {
        double r;
        switch (op) {
            case '+': r = a + b; break;
            case '-': r = a - b; break;
            case '*': case 'x': case '\u00d7': r = a * b; break;
            default:
                if (b == 0) {
                    return "I can't divide by zero.";
                }
                r = a / b;
        }
        if (r == Math.floor(r) && !Double.isInfinite(r)) {
            return "The answer is " + (long) r;
        }
        return "The answer is " + String.format("%.4f", r).replaceAll("0+$", "");
    }
}
