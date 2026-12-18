import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;
import javax.swing.SwingUtilities;

/**
 * Usage:
 *   java Main          -> desktop GUI (default)
 *   java Main web      -> web interface at http://localhost:8080
 *   java Main cli      -> console chat
 */
public class Main {

    public static void main(String[] args) throws Exception {
        String mode = args.length > 0 ? args[0].toLowerCase() : "gui";

        Path faq = Paths.get("faq.txt");
        ChatBot bot = new ChatBot(faq);

        switch (mode) {
            case "web":
                WebServer.start(bot, Paths.get("web", "index.html"), 8080);
                break;
            case "cli":
                runConsole(bot);
                break;
            default:
                SwingUtilities.invokeLater(() -> new ChatGUI(bot).setVisible(true));
        }
    }

    private static void runConsole(ChatBot bot) {
        System.out.println("SmartAssist: Hello! Type 'bye' to exit.");
        Scanner in = new Scanner(System.in);
        while (true) {
            System.out.print("You: ");
            if (!in.hasNextLine()) {
                break;
            }
            String line = in.nextLine();
            String reply = bot.reply(line);
            System.out.println("SmartAssist: " + reply);
            if (line.trim().toLowerCase().matches("^(bye|goodbye|quit|exit)\\b.*")) {
                break;
            }
        }
    }
}
