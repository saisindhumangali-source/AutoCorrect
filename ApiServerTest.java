import com.sun.net.httpserver.HttpServer;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

/**
 * End-to-end integration tests for REST API endpoints and static UI serving.
 * Starts ApiServer on an ephemeral local port, probes endpoints via HttpClient, and shuts down cleanly.
 */
public class ApiServerTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        SearchEngine engine = SearchEngine.fromFile(DictionaryReader.DEFAULT_PATH);
        HttpServer server = ApiServer.createServer(engine, 0);
        server.start();

        int port = server.getAddress().getPort();
        String baseUrl = "http://localhost:" + port;
        HttpClient client = HttpClient.newHttpClient();

        System.out.println("Running AutoCorrect API & UI Tests on " + baseUrl + "...\n");

        try {
            // 1. /api/health
            HttpResponse<String> health = get(client, baseUrl + "/api/health");
            assertEquals(200, health.statusCode(), "health status 200");
            assertContains(health.body(), "\"status\":\"ok\"", "health status ok");
            assertContains(health.body(), "\"dictionarySize\":" + engine.getDictionarySize(), "health dictionarySize");

            // 2. /api/stats
            HttpResponse<String> stats = get(client, baseUrl + "/api/stats");
            assertEquals(200, stats.statusCode(), "stats status 200");
            assertContains(stats.body(), "\"city\":", "stats contains city category");
            assertContains(stats.body(), "\"institution\":", "stats contains institution category");
            assertContains(stats.body(), "\"state\":", "stats contains state category");
            assertContains(stats.body(), "\"examples\":[", "stats contains examples");

            // 3. /api/search (optimized, URL-encoded multi-word query)
            HttpResponse<String> searchOpt = get(client, baseUrl + "/api/search?q=iit%20bomby&maxDistance=2&mode=optimized&limit=5");
            assertEquals(200, searchOpt.statusCode(), "search optimized status 200");
            assertContains(searchOpt.body(), "\"mode\":\"optimized\"", "search reports optimized mode");
            assertContains(searchOpt.body(), "\"didYouMean\":\"IIT Bombay\"", "search didYouMean IIT Bombay");
            assertContains(searchOpt.body(), "\"exactMatch\":false", "search exactMatch false");

            // 4. /api/search (naive)
            HttpResponse<String> searchNaive = get(client, baseUrl + "/api/search?q=bengalor&mode=naive");
            assertEquals(200, searchNaive.statusCode(), "search naive status 200");
            assertContains(searchNaive.body(), "\"mode\":\"naive\"", "search reports naive mode");
            assertContains(searchNaive.body(), "\"eliminatedCandidates\":0", "naive eliminates 0");
            assertContains(searchNaive.body(), "\"didYouMean\":\"Bengaluru\"", "naive finds Bengaluru");

            // 5. /api/search (exact match)
            HttpResponse<String> exact = get(client, baseUrl + "/api/search?q=Mumbai");
            assertEquals(200, exact.statusCode(), "exact match status 200");
            assertContains(exact.body(), "\"exactMatch\":true", "exactMatch true for Mumbai");
            assertContains(exact.body(), "\"didYouMean\":null", "didYouMean null for exact match");

            // 6. /api/compare
            HttpResponse<String> compare = get(client, baseUrl + "/api/compare?q=hyderbad&maxDistance=2");
            assertEquals(200, compare.statusCode(), "compare status 200");
            assertContains(compare.body(), "\"naive\":{", "compare has naive object");
            assertContains(compare.body(), "\"optimized\":{", "compare has optimized object");
            assertContains(compare.body(), "\"summary\":{", "compare has summary object");
            assertContains(compare.body(), "\"didYouMean\":\"Hyderabad\"", "compare finds Hyderabad");

            // 7. Validation errors (400)
            HttpResponse<String> badMode = get(client, baseUrl + "/api/search?q=pune&mode=turbo");
            assertEquals(400, badMode.statusCode(), "invalid mode returns 400");

            HttpResponse<String> badDist = get(client, baseUrl + "/api/search?q=pune&maxDistance=99");
            assertEquals(400, badDist.statusCode(), "out-of-range maxDistance returns 400");

            HttpResponse<String> badLimit = get(client, baseUrl + "/api/search?q=pune&limit=abc");
            assertEquals(400, badLimit.statusCode(), "non-numeric limit returns 400");

            // 8. Unknown route (404) & disallowed method (405)
            HttpResponse<String> notFound = get(client, baseUrl + "/api/unknown");
            assertEquals(404, notFound.statusCode(), "unknown route returns 404");

            HttpRequest postReq = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/api/health"))
                    .POST(HttpRequest.BodyPublishers.noBody())
                    .build();
            HttpResponse<String> postResp = client.send(postReq, HttpResponse.BodyHandlers.ofString());
            assertEquals(405, postResp.statusCode(), "POST returns 405");

            // 9. CORS header present
            assertEquals(
                    "*",
                    health.headers().firstValue("Access-Control-Allow-Origin").orElse(""),
                    "CORS header allows *");

            // 10. Static UI, assets & /api/benchmark
            HttpResponse<String> index = get(client, baseUrl + "/");
            assertEquals(200, index.statusCode(), "UI root returns 200");
            assertContains(index.headers().firstValue("Content-Type").orElse(""), "text/html", "UI root is text/html");
            assertContains(index.body(), "FormSpell", "UI root contains FormSpell");

            HttpResponse<String> css = get(client, baseUrl + "/styles.css");
            assertEquals(200, css.statusCode(), "styles.css returns 200");

            HttpResponse<String> js = get(client, baseUrl + "/app.js");
            assertEquals(200, js.statusCode(), "app.js returns 200");

            HttpResponse<String> bench = get(client, baseUrl + "/api/benchmark");
            assertEquals(200, bench.statusCode(), "api/benchmark returns 200");
            assertContains(bench.body(), "\"dictionarySize\": 500000", "benchmark contains 500000 row");

            HttpRequest pngReq = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/benchmark_results/latency_vs_size.png"))
                    .GET()
                    .build();
            HttpResponse<byte[]> pngResp = client.send(pngReq, HttpResponse.BodyHandlers.ofByteArray());
            assertEquals(200, pngResp.statusCode(), "benchmark PNG chart returns 200");
            assertContains(pngResp.headers().firstValue("Content-Type").orElse(""), "image/png", "chart is image/png");

            // 11. Path traversal explicitly rejected with 403
            HttpResponse<String> traversal = get(client, baseUrl + "/benchmark_results/..%2Fdictionary.txt");
            assertEquals(403, traversal.statusCode(), "encoded traversal returns 403 Forbidden");
        } finally {
            server.stop(0);
        }

        System.out.println("\n==========================================");
        System.out.printf("API Test Results: %d passed, %d failed%n", passed, failed);
        System.out.println("==========================================");

        if (failed > 0) {
            System.exit(1);
        }
    }

    private static HttpResponse<String> get(HttpClient client, String url) throws Exception {
        HttpRequest req = HttpRequest.newBuilder().uri(URI.create(url)).GET().build();
        return client.send(req, HttpResponse.BodyHandlers.ofString());
    }

    private static void assertEquals(Object expected, Object actual, String testName) {
        if ((expected == null && actual == null) || (expected != null && expected.equals(actual))) {
            passed++;
            System.out.println("[PASS] " + testName);
        } else {
            failed++;
            System.out.println("[FAIL] " + testName + " — expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertContains(String body, String expectedSubstring, String testName) {
        if (body != null && body.contains(expectedSubstring)) {
            passed++;
            System.out.println("[PASS] " + testName);
        } else {
            failed++;
            System.out.println("[FAIL] " + testName + " — missing: " + expectedSubstring + " in: " + body);
        }
    }
}
