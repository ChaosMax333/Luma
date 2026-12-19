import com.sun.net.httpserver.*;
import java.net.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.languagetool.*;
import org.languagetool.tools.RuleMatchesAsJsonSerializer;

/** Single-user development bridge for USB. No query/body logging, no CORS, one request at a time. */
public final class LocalServer {
    private static final Map<String,JLanguageTool> tools = new HashMap<>();
    private static final int PORT = 18081;
    public static void main(String[] args) throws Exception {
        for (String code : List.of("en-US","fr")) {
            var engine = new JLanguageTool(Languages.getLanguageForShortCode(code));
            engine.check(code.equals("fr") ? "Elle est ici." : "She is here.");
            tools.put(code,engine);
        }
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1",PORT),4);
        server.createContext("/v2/check", LocalServer::handle);
        server.start();
        System.out.println("Ready on loopback " + PORT);
    }
    private static void handle(HttpExchange exchange) throws IOException {
        try (exchange) {
            var headers = exchange.getRequestHeaders();
            if (!exchange.getRequestMethod().equals("POST") || !exchange.getRequestURI().toString().equals("/v2/check")
                || headers.containsKey("Origin") || !("127.0.0.1:"+PORT).equals(headers.getFirst("Host"))
                || !"Luma".equals(headers.getFirst("X-Luma-Client"))) {
                exchange.sendResponseHeaders(403,-1);
                return;
            }
            byte[] data = exchange.getRequestBody().readNBytes(65537);
            if (data.length > 65536) { exchange.sendResponseHeaders(413,-1); return; }
            byte[] bytes;
            try {
                var fields = new HashMap<String,String>();
                for (String field : new String(data,StandardCharsets.UTF_8).split("&")) {
                    String[] pair = field.split("=",2);
                    fields.put(pair[0],URLDecoder.decode(pair[1],StandardCharsets.UTF_8));
                }
                var engine = Objects.requireNonNull(tools.get(fields.get("language")));
                String text = Objects.requireNonNull(fields.get("text"));
                if (text.isBlank() || text.length() > 4000) throw new IllegalArgumentException();
                var language = engine.getLanguage();
                String response = new RuleMatchesAsJsonSerializer().ruleMatchesToJson(engine.check(text),text,35,
                    new DetectedLanguage(language,language));
                bytes = response.getBytes(StandardCharsets.UTF_8);
            } catch (Exception ignored) {
                exchange.sendResponseHeaders(400,-1);
                return;
            }
            exchange.getResponseHeaders().set("Content-Type","application/json; charset=utf-8");
            exchange.getResponseHeaders().set("Cache-Control","no-store");
            exchange.sendResponseHeaders(200,bytes.length);
            exchange.getResponseBody().write(bytes);
        }
    }
}
