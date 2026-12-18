import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.*;
import java.awt.*;

/** Desktop chat window built with Java Swing. */
public class ChatGUI extends JFrame {

    private static final String BOT_NAME = "SmartAssist";

    private final ChatBot bot;
    private final JTextPane chatPane = new JTextPane();
    private final JTextField inputField = new JTextField();
    private final JButton sendButton = new JButton("Send");
    private final JLabel statusLabel = new JLabel(" ");

    public ChatGUI(ChatBot bot) {
        super("SmartAssist - AI Chatbot");
        this.bot = bot;
        buildUi();
        appendMessage(BOT_NAME, "Hello! I'm SmartAssist. Ask me about orders, shipping, returns, "
                + "payments or your account. Type 'help' to see what I can do.", false);
    }

    private void buildUi() {
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(520, 640);
        setLocationRelativeTo(null);
        setLayout(new BorderLayout(0, 0));

        // header
        JLabel header = new JLabel("  SmartAssist  \u2022  Online");
        header.setOpaque(true);
        header.setBackground(new Color(33, 97, 190));
        header.setForeground(Color.WHITE);
        header.setFont(new Font("SansSerif", Font.BOLD, 16));
        header.setBorder(new EmptyBorder(12, 10, 12, 10));
        add(header, BorderLayout.NORTH);

        // conversation area
        chatPane.setEditable(false);
        chatPane.setBackground(new Color(245, 247, 250));
        chatPane.setBorder(new EmptyBorder(10, 12, 10, 12));
        add(new JScrollPane(chatPane), BorderLayout.CENTER);

        // input area
        JPanel bottom = new JPanel(new BorderLayout(8, 4));
        bottom.setBorder(new EmptyBorder(8, 10, 8, 10));
        inputField.setFont(new Font("SansSerif", Font.PLAIN, 14));
        sendButton.setBackground(new Color(33, 97, 190));
        sendButton.setForeground(Color.WHITE);
        sendButton.setFocusPainted(false);
        statusLabel.setFont(new Font("SansSerif", Font.ITALIC, 12));
        statusLabel.setForeground(Color.GRAY);
        bottom.add(statusLabel, BorderLayout.NORTH);
        bottom.add(inputField, BorderLayout.CENTER);
        bottom.add(sendButton, BorderLayout.EAST);
        add(bottom, BorderLayout.SOUTH);

        sendButton.addActionListener(e -> sendMessage());
        inputField.addActionListener(e -> sendMessage()); // Enter key
    }

    private void sendMessage() {
        final String text = inputField.getText().trim();
        if (text.isEmpty()) {
            return;
        }
        inputField.setText("");
        appendMessage("You", text, true);
        setBusy(true);

        // short delay so the reply feels like a real conversation
        javax.swing.Timer timer = new javax.swing.Timer(500, e -> {
            appendMessage(BOT_NAME, bot.reply(text), false);
            setBusy(false);
        });
        timer.setRepeats(false);
        timer.start();
    }

    private void setBusy(boolean busy) {
        statusLabel.setText(busy ? BOT_NAME + " is typing..." : " ");
        sendButton.setEnabled(!busy);
        inputField.setEnabled(!busy);
        if (!busy) {
            inputField.requestFocusInWindow();
        }
    }

    private void appendMessage(String sender, String text, boolean fromUser) {
        StyledDocument doc = chatPane.getStyledDocument();
        Color accent = fromUser ? new Color(33, 97, 190) : new Color(30, 130, 76);

        SimpleAttributeSet nameStyle = new SimpleAttributeSet();
        StyleConstants.setBold(nameStyle, true);
        StyleConstants.setFontSize(nameStyle, 12);
        StyleConstants.setForeground(nameStyle, accent);

        SimpleAttributeSet bodyStyle = new SimpleAttributeSet();
        StyleConstants.setFontSize(bodyStyle, 14);
        StyleConstants.setForeground(bodyStyle, Color.DARK_GRAY);

        try {
            int start = doc.getLength();
            doc.insertString(start, sender + "\n", nameStyle);
            doc.insertString(doc.getLength(), text + "\n\n", bodyStyle);

            SimpleAttributeSet paragraph = new SimpleAttributeSet();
            StyleConstants.setAlignment(paragraph, fromUser ? StyleConstants.ALIGN_RIGHT : StyleConstants.ALIGN_LEFT);
            doc.setParagraphAttributes(start, doc.getLength() - start, paragraph, false);
            chatPane.setCaretPosition(doc.getLength());
        } catch (BadLocationException ex) {
            ex.printStackTrace();
        }
    }
}
