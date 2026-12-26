import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Lightweight, zero-dependency REST API server built on Java's HttpServer.
 *
 * Endpoints:
 *   GET /api/health
 *   GET /api/stats
 *   GET /api/search?q=<query>&maxDistance=2&mode=optimized|naive&limit=5
 *   GET /api/compare?q=<query>&maxDistance=2&limit=5
 */
public class ApiServer {

    private static final int DEFAULT_PORT = 8080;
    private static final int MIN_DISTANCE = 0;
    private static final int MAX_DISTANCE_LIMIT = 5;
    private static final int MIN_LIMIT = 1;
    private static final int MAX_LIMIT = 20;

    private static final List<String> EXAMPLE_QUERIES = Arrays.asList(
            "bengalor",
            "hyderbad",
            "mubai",
            "iit bomby",
            "bits pilni",
            "standford university",
            "maharastra",
            "tamil nad");

    public static void main(String[] args) throws IOException {
        int port = resolvePort(args);
        String dictPath = System.getenv().getOrDefault("DICTIONARY_PATH", DictionaryReader.DEFAULT_PATH);

        SearchEngine engine = SearchEngine.fromFile(dictPath);
        HttpServer server = createServer(engine, port);
        server.start();

        int boundPort = server.getAddress().getPort();
        System.out.println("===================================================");
        System.out.println("  Online Form Validator — AutoCorrect API Server");
        System.out.println("  Listening on: http://localhost:" + boundPort);
        System.out.println("  Dictionary entries loaded: " + engine.getDictionarySize());
        System.out.println("===================================================");
        System.out.println("Endpoints:");
        System.out.println("  GET /api/health");
        System.out.println("  GET /api/stats");
        System.out.println("  GET /api/search?q=bengalor&maxDistance=2&mode=optimized&limit=5");
        System.out.println("  GET /api/compare?q=bengalor&maxDistance=2&limit=5");
        System.out.println("  GET /api/benchmark");
        System.out.println("  UI:  http://localhost:" + boundPort + "/");
    }

    public static HttpServer createServer(SearchEngine engine, int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);
        ExecutorService executor = Executors.newFixedThreadPool(8, r -> {
            Thread t = new Thread(r);
            t.setDaemon(true);
            return t;
        });
        server.setExecutor(executor);

        Map<String, Integer> categoryCounts = countCategories(engine.getDictionary());

        server.createContext("/api/health", exchange -> {
            if (!handlePreflightAndMethod(exchange)) return;
            sendJson(exchange, 200, JsonUtil.health(engine.getDictionarySize()));
        });

        server.createContext("/api/stats", exchange -> {
            if (!handlePreflightAndMethod(exchange)) return;
            sendJson(exchange, 200, JsonUtil.stats(engine.getDictionarySize(), categoryCounts, EXAMPLE_QUERIES));
        });

        server.createContext("/api/search", exchange -> {
            if (!handlePreflightAndMethod(exchange)) return;
            handleSearch(exchange, engine);
        });

        server.createContext("/api/compare", exchange -> {
            if (!handlePreflightAndMethod(exchange)) return;
            handleCompare(exchange, engine);
        });

        server.createContext("/api/benchmark", exchange -> {
            if (!handlePreflightAndMethod(exchange)) return;
            serveFile(exchange, Path.of("benchmark_results", "results.json"), "application/json; charset=UTF-8");
        });

        server.createContext("/benchmark_results/", exchange -> {
            if (!handlePreflightAndMethod(exchange)) return;
            String reqPath = exchange.getRequestURI().getPath();
            String relative = reqPath.substring("/benchmark_results/".length());
            serveStaticFromDir(exchange, Path.of("benchmark_results"), relative);
        });

        server.createContext("/", exchange -> {
            if (!handlePreflightAndMethod(exchange)) return;
            String reqPath = exchange.getRequestURI().getPath();
            if (reqPath.startsWith("/api/")) {
                sendJson(exchange, 404, JsonUtil.error("Endpoint not found. Try /api/health, /api/stats, /api/search, /api/compare, or /api/benchmark."));
                return;
            }
            String relative = reqPath.equals("/") ? "index.html" : reqPath.substring(1);
            serveStaticFromDir(exchange, Path.of("web"), relative);
        });

        return server;
    }

    private static void handleSearch(HttpExchange exchange, SearchEngine engine) throws IOException {
        Map<String, String> params = parseQueryParams(exchange.getRequestURI().getRawQuery());

        String query = params.getOrDefault("q", "");
        String mode = params.getOrDefault("mode", "optimized").trim().toLowerCase(Locale.ROOT);
        if (!mode.equals("optimized") && !mode.equals("naive")) {
            sendJson(exchange, 400, JsonUtil.error("Invalid mode '" + mode + "'. Use 'optimized' or 'naive'."));
            return;
        }

        int maxDistance;
        int limit;
        try {
            maxDistance = parseIntInRange(params.get("maxDistance"), SearchEngine.DEFAULT_MAX_DISTANCE,
                    MIN_DISTANCE, MAX_DISTANCE_LIMIT, "maxDistance");
            limit = parseIntInRange(params.get("limit"), SearchEngine.DEFAULT_LIMIT,
                    MIN_LIMIT, MAX_LIMIT, "limit");
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, JsonUtil.error(e.getMessage()));
            return;
        }

        boolean useOptimized = mode.equals("optimized");
        SearchResult result = engine.search(query, maxDistance, limit, useOptimized);
        sendJson(exchange, 200, JsonUtil.searchResult(result));
    }

    private static void handleCompare(HttpExchange exchange, SearchEngine engine) throws IOException {
        Map<String, String> params = parseQueryParams(exchange.getRequestURI().getRawQuery());

        String query = params.getOrDefault("q", "");
        int maxDistance;
        int limit;
        try {
            maxDistance = parseIntInRange(params.get("maxDistance"), SearchEngine.DEFAULT_MAX_DISTANCE,
                    MIN_DISTANCE, MAX_DISTANCE_LIMIT, "maxDistance");
            limit = parseIntInRange(params.get("limit"), SearchEngine.DEFAULT_LIMIT,
                    MIN_LIMIT, MAX_LIMIT, "limit");
        } catch (IllegalArgumentException e) {
            sendJson(exchange, 400, JsonUtil.error(e.getMessage()));
            return;
        }

        SearchResult naive = engine.searchNaive(query, maxDistance, limit);
        SearchResult optimized = engine.searchOptimized(query, maxDistance, limit);
        sendJson(exchange, 200, JsonUtil.compareResult(naive, optimized));
    }

    private static boolean handlePreflightAndMethod(HttpExchange exchange) throws IOException {
        Headers headers = exchange.getResponseHeaders();
        headers.set("Access-Control-Allow-Origin", "*");
        headers.set("Access-Control-Allow-Methods", "GET, OPTIONS");
        headers.set("Access-Control-Allow-Headers", "Content-Type");

        String method = exchange.getRequestMethod();
        if ("OPTIONS".equalsIgnoreCase(method)) {
            exchange.sendResponseHeaders(204, -1);
            exchange.close();
            return false;
        }
        if (!"GET".equalsIgnoreCase(method)) {
            sendJson(exchange, 405, JsonUtil.error("Method not allowed. Only GET is supported."));
            return false;
        }
        return true;
    }

    private static void sendJson(HttpExchange exchange, int statusCode, String jsonBody) throws IOException {
        byte[] bytes = jsonBody.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json; charset=UTF-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static void serveStaticFromDir(HttpExchange exchange, Path baseDir, String relativePath) throws IOException {
        if (relativePath == null || relativePath.isEmpty() || relativePath.contains("..")) {
            sendJson(exchange, 403, JsonUtil.error("Forbidden path."));
            return;
        }
        Path normalizedBase = baseDir.toAbsolutePath().normalize();
        Path resolved = normalizedBase.resolve(relativePath).normalize();
        if (!resolved.startsWith(normalizedBase)) {
            sendJson(exchange, 403, JsonUtil.error("Forbidden path."));
            return;
        }
        serveFile(exchange, resolved, contentTypeFor(resolved.toString()));
    }

    private static void serveFile(HttpExchange exchange, Path file, String contentType) throws IOException {
        if (!Files.exists(file) || !Files.isRegularFile(file)) {
            sendJson(exchange, 404, JsonUtil.error("File not found."));
            return;
        }
        byte[] bytes = Files.readAllBytes(file);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private static String contentTypeFor(String filename) {
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".html")) return "text/html; charset=UTF-8";
        if (lower.endsWith(".css")) return "text/css; charset=UTF-8";
        if (lower.endsWith(".js")) return "application/javascript; charset=UTF-8";
        if (lower.endsWith(".json")) return "application/json; charset=UTF-8";
        if (lower.endsWith(".png")) return "image/png";
        if (lower.endsWith(".svg")) return "image/svg+xml";
        if (lower.endsWith(".csv")) return "text/csv; charset=UTF-8";
        return "application/octet-stream";
    }

    private static Map<String, String> parseQueryParams(String rawQuery) {
        Map<String, String> params = new HashMap<>();
        if (rawQuery == null || rawQuery.isEmpty()) {
            return params;
        }
        String[] pairs = rawQuery.split("&");
        for (String pair : pairs) {
            if (pair.isEmpty()) continue;
            int idx = pair.indexOf('=');
            if (idx >= 0) {
                String key = URLDecoder.decode(pair.substring(0, idx), StandardCharsets.UTF_8);
                String val = URLDecoder.decode(pair.substring(idx + 1), StandardCharsets.UTF_8);
                params.put(key, val);
            } else {
                String key = URLDecoder.decode(pair, StandardCharsets.UTF_8);
                params.put(key, "");
            }
        }
        return params;
    }

    private static int parseIntInRange(String raw, int defaultVal, int min, int max, String name) {
        if (raw == null || raw.trim().isEmpty()) {
            return defaultVal;
        }
        int parsed;
        try {
            parsed = Integer.parseInt(raw.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Invalid integer for '" + name + "': " + raw);
        }
        if (parsed < min || parsed > max) {
            throw new IllegalArgumentException(
                    "Parameter '" + name + "' must be between " + min + " and " + max + ".");
        }
        return parsed;
    }

    private static Map<String, Integer> countCategories(List<WordEntry> dictionary) {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (WordEntry entry : dictionary) {
            counts.put(entry.category, counts.getOrDefault(entry.category, 0) + 1);
        }
        return counts;
    }

    private static int resolvePort(String[] args) {
        if (args.length > 0) {
            return Integer.parseInt(args[0]);
        }
        String envPort = System.getenv("PORT");
        if (envPort != null && !envPort.trim().isEmpty()) {
            return Integer.parseInt(envPort.trim());
        }
        return DEFAULT_PORT;
    }
}
