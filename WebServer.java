import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Web interface: serves web/index.html and exposes POST /chat (plain text in, plain text out).
 * Uses only the JDK's built-in HTTP server - no external libraries required.
 */
public class WebServer {

    public static void start(final ChatBot bot, final Path htmlFile, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", exchange -> {
            byte[] page = Files.readAllBytes(htmlFile);
            send(exchange, 200, "text/html; charset=utf-8", page);
        });

        server.createContext("/chat", exchange -> {
            if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
                send(exchange, 405, "text/plain; charset=utf-8", "Use POST".getBytes(StandardCharsets.UTF_8));
                return;
            }
            String message = new String(readAll(exchange.getRequestBody()), StandardCharsets.UTF_8);
            String reply = bot.reply(message);
            send(exchange, 200, "text/plain; charset=utf-8", reply.getBytes(StandardCharsets.UTF_8));
        });

        server.start();
        System.out.println("Web chatbot running at  http://localhost:" + port + "  (Ctrl+C to stop)");
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) != -1) {
            out.write(buf, 0, n);
        }
        return out.toByteArray();
    }

    private static void send(HttpExchange ex, int status, String type, byte[] body) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(status, body.length);
        OutputStream os = ex.getResponseBody();
        os.write(body);
        os.close();
    }
}
