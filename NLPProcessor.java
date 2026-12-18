import java.util.*;

/**
 * Natural Language Processing helpers:
 *   1. Tokenization          - split text into lowercase words
 *   2. Stop-word removal     - drop words that carry little meaning ("the", "is" ...)
 *   3. Synonym normalisation - map different words with the same meaning to one token
 *   4. Stemming              - reduce words to a root form ("shipping" -> "ship")
 *   5. Edit distance         - used for spelling-mistake tolerance
 */
public class NLPProcessor {

    private static final Set<String> STOP_WORDS = new HashSet<String>(Arrays.asList(
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "am", "do", "does", "did",
            "to", "of", "in", "on", "at", "for", "and", "or", "it", "its", "this", "that", "these",
            "those", "i", "me", "my", "we", "our", "you", "your", "can", "could", "would", "should",
            "will", "shall", "may", "please", "tell", "with", "about", "there", "how", "what", "when",
            "where", "who", "whom", "which", "why", "if", "so", "as", "by", "from", "get", "want",
            "need", "know", "like", "any", "some", "just", "have", "has", "hi", "hello", "us"));

    private static final Map<String, String> SYNONYMS = new HashMap<String, String>();

    static {
        addSynonyms("price", "cost", "costs", "fee", "fees", "charge", "charges", "pricing", "prices", "rate", "rates");
        addSynonyms("contact", "phone", "telephone", "reach", "call", "mobile");
        addSynonyms("ship", "delivery", "deliver", "delivered", "shipping", "shipped", "courier", "dispatch");
        addSynonyms("pay", "payment", "payments", "paying", "pays");
        addSynonyms("hours", "timing", "timings", "open", "opening", "schedule");
        addSynonyms("cancel", "cancellation", "cancelled", "canceled", "cancelling");
        addSynonyms("password", "passcode", "pwd");
        addSynonyms("signup", "register", "registration", "enroll", "join");
        addSynonyms("login", "log", "signin");
        addSynonyms("return", "returns", "exchange", "replace", "replacement");
        addSynonyms("refund", "refunds", "refunded", "moneyback", "reimburse");
        addSynonyms("discount", "coupon", "promo", "offer", "offers", "voucher", "deal", "deals");
        addSynonyms("track", "tracking", "locate", "whereabouts");
        addSynonyms("buy", "purchase", "purchasing", "order", "orders", "ordering", "ordered");
    }

    private static void addSynonyms(String canonical, String... words) {
        for (String w : words) {
            SYNONYMS.put(w, canonical);
        }
    }

    /** Lowercase and split into alphanumeric words. */
    public static List<String> tokenize(String text) {
        List<String> tokens = new ArrayList<String>();
        if (text == null) {
            return tokens;
        }
        String cleaned = text.toLowerCase(Locale.ROOT).replace("'", "");
        for (String part : cleaned.split("[^a-z0-9]+")) {
            if (!part.isEmpty()) {
                tokens.add(part);
            }
        }
        return tokens;
    }

    /** Full pipeline: tokenize -> remove stop words -> synonyms -> stem. */
    public static List<String> preprocess(String text) {
        List<String> result = new ArrayList<String>();
        for (String token : tokenize(text)) {
            if (STOP_WORDS.contains(token)) {
                continue;
            }
            String canonical = SYNONYMS.containsKey(token) ? SYNONYMS.get(token) : token;
            result.add(stem(canonical));
        }
        return result;
    }

    /** A small rule-based stemmer (simplified suffix stripping). */
    public static String stem(String word) {
        String s = word;
        if (s.length() <= 3) {
            return s;
        }
        if (s.endsWith("ies") && s.length() > 4) {
            s = s.substring(0, s.length() - 3) + "y";
        } else if (s.endsWith("sses") || s.endsWith("ches") || s.endsWith("shes") || s.endsWith("xes")) {
            s = s.substring(0, s.length() - 2);
        } else {
            String[] suffixes = {"ations", "ation", "ings", "ing", "ments", "ment", "ness",
                    "edly", "ed", "ers", "er", "ly", "s"};
            for (String suffix : suffixes) {
                if (s.endsWith(suffix) && s.length() - suffix.length() >= 3) {
                    if (suffix.equals("s") && s.endsWith("ss")) {
                        break; // "address" must stay "address"
                    }
                    s = s.substring(0, s.length() - suffix.length());
                    break;
                }
            }
        }
        if (s.length() > 4 && s.endsWith("e")) {
            s = s.substring(0, s.length() - 1);
        }
        int n = s.length();
        if (n > 3 && s.charAt(n - 1) == s.charAt(n - 2) && "lsz".indexOf(s.charAt(n - 1)) < 0) {
            s = s.substring(0, n - 1); // "shipp" -> "ship"
        }
        return s;
    }

    /** Levenshtein edit distance between two words. */
    public static int editDistance(String a, String b) {
        int[] prev = new int[b.length() + 1];
        int[] curr = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            curr[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                curr[j] = Math.min(Math.min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost);
            }
            int[] tmp = prev;
            prev = curr;
            curr = tmp;
        }
        return prev[b.length()];
    }
}
