import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure Java HTTP server serving static HTML/CSS/JS files and REST conversion endpoints.
 */
public class TemperatureServer {

    private static final int DEFAULT_PORT = 8080;
    private static final int MAX_HISTORY = 12;

    private static final Pattern VALUE_PATTERN = Pattern.compile(
        "\"value\"\\s*:\\s*(?:\"([^\"]*)\"|(-?\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?)|null)"
    );
    private static final Pattern UNIT_PATTERN = Pattern.compile(
        "\"unit\"\\s*:\\s*\"([^\"]*)\""
    );
    private static final Pattern SAVE_PATTERN = Pattern.compile(
        "\"save\"\\s*:\\s*(true|false)"
    );

    private static final Deque<TemperatureConverter.ConversionResult> HISTORY = new ArrayDeque<>();

    public static void main(String[] args) throws IOException {
        int port = resolvePort();
        Path publicDir = Paths.get("public").toAbsolutePath().normalize();

        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.createContext("/api/health", TemperatureServer::handleHealth);
        server.createContext("/api/convert", TemperatureServer::handleConvert);
        server.createContext("/api/history", TemperatureServer::handleHistory);
        server.createContext("/", exchange -> handleStatic(exchange, publicDir));
        server.setExecutor(Executors.newVirtualThreadPerTaskExecutor());
        server.start();

        System.out.println("Java Temperature Converter server running at http://localhost:" + port);
    }

    private static int resolvePort() {
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.isBlank()) {
            try {
                return Integer.parseInt(envPort.trim());
            } catch (NumberFormatException ignored) {
                // Fall back to default port
            }
        }
        return DEFAULT_PORT;
    }

    private static void handleHealth(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed.\"}");
            return;
        }
        sendJson(exchange, 200, "{\"status\":\"ok\",\"backend\":\"Java\"}");
    }

    private static void handleConvert(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendJson(exchange, 405, "{\"error\":\"Method not allowed. Use POST.\"}");
            return;
        }

        String body = readBody(exchange.getRequestBody());
        String rawValue = extractValue(body);
        String rawUnit = extractMatch(UNIT_PATTERN, body, 1);
        String saveFlag = extractMatch(SAVE_PATTERN, body, 1);
        boolean save = saveFlag == null || Boolean.parseBoolean(saveFlag);

        try {
            TemperatureConverter.ConversionResult result = TemperatureConverter.convert(rawValue, rawUnit);
            if (save) {
                synchronized (HISTORY) {
                    HISTORY.addFirst(result);
                    while (HISTORY.size() > MAX_HISTORY) {
                        HISTORY.removeLast();
                    }
                }
            }
            sendJson(exchange, 200, resultToJson(result));
        } catch (IllegalArgumentException ex) {
            sendJson(exchange, 400, "{\"error\":\"" + escapeJson(ex.getMessage()) + "\"}");
        }
    }

    private static void handleHistory(HttpExchange exchange) throws IOException {
        String method = exchange.getRequestMethod().toUpperCase();
        if ("GET".equals(method)) {
            List<TemperatureConverter.ConversionResult> snapshot;
            synchronized (HISTORY) {
                snapshot = new ArrayList<>(HISTORY);
            }
            StringBuilder sb = new StringBuilder("{\"history\":[");
            for (int i = 0; i < snapshot.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append(resultToJson(snapshot.get(i)));
            }
            sb.append("]}");
            sendJson(exchange, 200, sb.toString());
            return;
        }

        if ("DELETE".equals(method)) {
            synchronized (HISTORY) {
                HISTORY.clear();
            }
            sendJson(exchange, 200, "{\"cleared\":true}");
            return;
        }

        sendJson(exchange, 405, "{\"error\":\"Method not allowed.\"}");
    }

    private static void handleStatic(HttpExchange exchange, Path publicDir) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        String requestPath = exchange.getRequestURI().getPath();
        if (requestPath == null || requestPath.equals("/")) {
            requestPath = "/index.html";
        }

        Path resolved = publicDir.resolve(requestPath.substring(1)).normalize();
        if (!resolved.startsWith(publicDir) || !Files.exists(resolved) || Files.isDirectory(resolved)) {
            sendText(exchange, 404, "Not Found");
            return;
        }

        byte[] content = Files.readAllBytes(resolved);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", contentTypeFor(resolved.getFileName().toString()));
        headers.set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, content.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(content);
        }
    }

    private static String contentTypeFor(String filename) {
        if (filename.endsWith(".html")) return "text/html; charset=utf-8";
        if (filename.endsWith(".css")) return "text/css; charset=utf-8";
        if (filename.endsWith(".js")) return "application/javascript; charset=utf-8";
        if (filename.endsWith(".json")) return "application/json; charset=utf-8";
        return "application/octet-stream";
    }

    private static String extractValue(String json) {
        Matcher matcher = VALUE_PATTERN.matcher(json);
        if (!matcher.find()) return null;
        if (matcher.group(1) != null) return matcher.group(1);
        return matcher.group(2);
    }

    private static String extractMatch(Pattern pattern, String json, int group) {
        Matcher matcher = pattern.matcher(json);
        return matcher.find() ? matcher.group(group) : null;
    }

    private static String readBody(InputStream in) throws IOException {
        return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    private static String resultToJson(TemperatureConverter.ConversionResult r) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"input\":{");
        sb.append("\"unit\":\"").append(r.inputUnit().name()).append("\",");
        sb.append("\"label\":\"").append(escapeJson(r.inputUnit().label)).append("\",");
        sb.append("\"symbol\":\"").append(escapeJson(r.inputUnit().symbol)).append("\",");
        sb.append("\"value\":").append(TemperatureConverter.formatNumber(r.inputValue())).append(',');
        sb.append("\"formatted\":\"").append(escapeJson(r.inputFormatted())).append("\"");
        sb.append("},");

        sb.append("\"all\":{");
        sb.append("\"celsius\":").append(TemperatureConverter.formatNumber(r.celsius())).append(',');
        sb.append("\"fahrenheit\":").append(TemperatureConverter.formatNumber(r.fahrenheit())).append(',');
        sb.append("\"kelvin\":").append(TemperatureConverter.formatNumber(r.kelvin()));
        sb.append("},");

        sb.append("\"condition\":\"").append(escapeJson(r.condition())).append("\",");
        sb.append("\"tone\":\"").append(escapeJson(r.tone())).append("\",");

        sb.append("\"conversions\":[");
        List<TemperatureConverter.ConvertedOutput> list = r.others();
        for (int i = 0; i < list.size(); i++) {
            TemperatureConverter.ConvertedOutput out = list.get(i);
            if (i > 0) sb.append(',');
            sb.append('{');
            sb.append("\"unit\":\"").append(out.unit().name()).append("\",");
            sb.append("\"label\":\"").append(escapeJson(out.label())).append("\",");
            sb.append("\"symbol\":\"").append(escapeJson(out.symbol())).append("\",");
            sb.append("\"value\":").append(TemperatureConverter.formatNumber(out.value())).append(',');
            sb.append("\"formatted\":\"").append(escapeJson(out.formatted())).append("\",");
            sb.append("\"formula\":\"").append(escapeJson(out.formula())).append("\"");
            sb.append('}');
        }
        sb.append("]}");
        return sb.toString();
    }

    private static String escapeJson(String s) {
        if (s == null) return "";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r");
    }

    private static void sendJson(HttpExchange exchange, int status, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }

    private static void sendText(HttpExchange exchange, int status, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(status, bytes.length);
        try (OutputStream out = exchange.getResponseBody()) {
            out.write(bytes);
        }
    }
}
