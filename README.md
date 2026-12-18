# SmartAssist - Java AI Chatbot

A chatbot written in plain Java (no external libraries) that combines rule-based answers with
NLP + TF-IDF machine-learning-style matching, with both a desktop GUI and a web interface.

## Run

Put all files in one folder (keep `faq.txt` and `web/index.html` beside the `.java` files).

```
javac *.java
java Main          # desktop GUI (Swing)
java Main web      # web interface -> open http://localhost:8080
java Main cli      # console chat
```

Requires Java 8 or newer.

## How it works

| Requirement | Where |
|---|---|
| NLP techniques | `NLPProcessor.java`: tokenization, stop-word removal, synonym mapping, stemming, edit-distance spell correction |
| Machine learning logic | `ChatBot.java`: TF-IDF vectors + cosine similarity to find the closest trained question |
| Rule-based answers | `ChatBot.java`: regex intents for greetings, thanks, time, date, maths, jokes, "my name is ..." |
| Trained on FAQs | `faq.txt` (`question | answer`, one per line, add more phrasings to improve accuracy) |
| GUI / web interface | `ChatGUI.java` (Swing) and `WebServer.java` + `web/index.html` |

Confidence handling: score >= 0.50 gives a direct answer, 0.25-0.50 gives an answer with a
"not completely sure" note, below 0.25 gives a fallback message.

## Teaching the bot at run time

Type in the chat: `teach: who is the ceo = Our CEO is Jane Doe.`
The pair is learned immediately and appended to `faq.txt`, so it is remembered next time.

## Ideas to extend

- Replace `faq.txt` with your own domain (college, bank, hospital, ...)
- Add intent confidence logging, or a database instead of a text file
- Swap TF-IDF for word embeddings or call an LLM API for unmatched questions
