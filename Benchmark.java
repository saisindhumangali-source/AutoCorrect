import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/**
 * Full Milestone 3 benchmark comparing Naive (full-dictionary 2D DP) vs.
 * Optimized (length-filtered rolling-row DP) across dictionary sizes:
 *   1,000 | 10,000 | 50,000 | 100,000 | 500,000
 *
 * Uses realistic mixed vocabulary (approved form entries + English/product/tech words
 * + multi-word locations/institutions of widely varying lengths), 100 queries per size
 * (85 typo queries + 15 no-match queries), repeated 5 times.
 *
 * Outputs:
 *   benchmark_results/results.csv
 *   benchmark_results/results.json
 */
public class Benchmark {

    private static final int[] DEFAULT_SIZES = {1_000, 10_000, 50_000, 100_000, 500_000};
    private static final int QUERIES_PER_SIZE = 100;
    private static final int TYPO_QUERY_COUNT = 85;
    private static final int REPETITIONS = 5;
    private static final int MAX_DISTANCE = 2;
    private static final int TOP_K = 5;
    private static final long RANDOM_SEED = 42L;

    private static final String[] COMMON_PREFIXES = {
        "north", "south", "east", "west", "new", "old", "lake", "river", "green", "blue",
        "sun", "star", "grand", "royal", "metro", "central", "silver", "golden", "prime", "swift",
        "smart", "cloud", "data", "cyber", "neo", "urban", "park", "hill", "valley", "bay",
        "high", "mount", "oak", "pine", "maple", "spring", "bright", "clear", "fair", "crest"
    };

    private static final String[] COMMON_CORES = {
        "wood", "field", "view", "bridge", "port", "ford", "ton", "burg", "ville", "land",
        "gate", "hall", "way", "crest", "ridge", "creek", "brook", "dale", "shire", "haven",
        "tech", "soft", "sys", "net", "ware", "byte", "core", "link", "flow", "grid",
        "lab", "hub", "ops", "dev", "app", "api", "kit", "pro", "max", "one",
        "cart", "shop", "mart", "box", "pay", "zone", "line", "edge", "mesh", "node"
    };

    private static final String[] INSTITUTION_TYPES = {
        "University", "College", "Institute", "Academy", "School",
        "Polytechnic", "Center", "Campus", "Foundation", "Council"
    };

    private static final String[] ENGLISH_WORDS = {
        "account", "address", "airport", "analysis", "android", "answer", "apartment", "application",
        "archive", "article", "balance", "battery", "benefit", "browser", "builder", "business",
        "calendar", "camera", "campus", "capital", "category", "certificate", "channel", "chapter",
        "checkout", "citizen", "climate", "cluster", "college", "comment", "company", "compiler",
        "computer", "concept", "confirm", "connect", "contact", "content", "control", "country",
        "courier", "culture", "current", "customer", "database", "default", "delivery", "deposit",
        "desktop", "details", "developer", "device", "diagram", "digital", "display", "district",
        "document", "download", "economy", "edition", "element", "endpoint", "engineer", "english",
        "evening", "example", "exchange", "express", "factory", "feature", "feedback", "finance",
        "firewall", "forward", "freedom", "function", "gallery", "gateway", "general", "grammar",
        "graphics", "grocery", "hardware", "heading", "healthy", "history", "holiday", "horizon",
        "hosting", "include", "indexer", "industry", "initial", "install", "invoice", "journal",
        "journey", "keyboard", "kitchen", "language", "laptop", "library", "license", "limited",
        "location", "machine", "manager", "mapping", "market", "measure", "medical", "meeting",
        "member", "memory", "message", "method", "metrics", "million", "minimum", "mission",
        "mobile", "module", "monitor", "morning", "network", "notebook", "nothing", "number",
        "officer", "opening", "opinion", "optical", "options", "ordered", "organic", "outcome",
        "package", "partner", "passage", "patient", "pattern", "payment", "pending", "perform",
        "picture", "planner", "plastic", "platform", "popular", "portion", "postfix", "postman",
        "primary", "printer", "privacy", "problem", "process", "product", "profile", "program",
        "project", "promise", "protect", "provide", "purpose", "quality", "quarter", "queries",
        "railway", "ranking", "receipt", "receive", "records", "recover", "recycle", "refresh",
        "regular", "release", "relieve", "renewal", "replace", "reports", "request", "require",
        "reserve", "resolve", "respect", "respond", "results", "revenue", "reverse", "reviews",
        "routing", "runtime", "samples", "sandbox", "scanner", "science", "scripts", "section",
        "segment", "sensors", "servers", "service", "session", "setting", "shadows", "sharing",
        "shelter", "signals", "silicon", "sitemap", "society", "sorting", "sources", "spatial",
        "speaker", "special", "startup", "station", "storage", "streams", "strings", "student",
        "subject", "summary", "support", "surface", "surveys", "symbols", "systems", "tablets",
        "targets", "teacher", "telecom", "tension", "testing", "texture", "theatre", "threads",
        "tickets", "toolbar", "tourism", "tracker", "traffic", "trainer", "transit", "tribute",
        "trigger", "utility", "upgrade", "uploads", "utility", "vaccine", "variant", "vehicle",
        "venture", "version", "village", "virtual", "visitor", "voltage", "voucher", "weather",
        "website", "weekend", "welcome", "western", "windows", "wireless", "workers", "writing"
    };

    private static final String[] NO_MATCH_QUERIES = {
        "zzzzqqqqxxxx", "qqvvjjkkxxww", "xxzzqqwwvv", "jjkkqqzzxx", "vvwwzzqqjj",
        "qxzjqxzjqx", "zzkkxxwwqqvv", "jjzzqqvvxxkk", "xxqqvvwwzzjjk", "qqzzxxjjvvwwk",
        "kzqxjvpwmz", "xqzvjkwqzm", "zqvxjkzmwq", "vzqkxjwzqm", "jqxzwvkzqm",
        "zzzzqqqqxxxx99999", "qxzjqxzjqxzjqxzjq", "vvwwxxzzqqjjkk"
    };

    private static class QueryCase {
        final String query;
        final String expectedWord; // null for unmatchable queries

        QueryCase(String query, String expectedWord) {
            this.query = query;
            this.expectedWord = expectedWord;
        }
    }

    private static class BenchmarkRow {
        final int dictionarySize;
        final int queriesPerRep;
        final int repetitions;
        final double naiveAvgLatencyMs;
        final double optimizedAvgLatencyMs;
        final double latencyReductionPct;
        final double speedupFactor;
        final long naiveTotalDpCalcs;
        final long optimizedTotalDpCalcs;
        final double dpReductionPct;
        final long eliminatedCandidates;
        final double eliminationPct;
        final double naivePeakDpBytes;
        final double optimizedPeakDpBytes;
        final double naiveTotalAllocatedMB;
        final double optimizedTotalAllocatedMB;
        final double naivePeakHeapMB;
        final double optimizedPeakHeapMB;
        final double precisionAt5Naive;
        final double precisionAt5Optimized;
        final int noMatchFalsePositives;

        BenchmarkRow(
                int dictionarySize,
                int queriesPerRep,
                int repetitions,
                double naiveAvgLatencyMs,
                double optimizedAvgLatencyMs,
                long naiveTotalDpCalcs,
                long optimizedTotalDpCalcs,
                long eliminatedCandidates,
                double naivePeakDpBytes,
                double optimizedPeakDpBytes,
                double naiveTotalAllocatedMB,
                double optimizedTotalAllocatedMB,
                double naivePeakHeapMB,
                double optimizedPeakHeapMB,
                double precisionAt5Naive,
                double precisionAt5Optimized,
                int noMatchFalsePositives) {
            this.dictionarySize = dictionarySize;
            this.queriesPerRep = queriesPerRep;
            this.repetitions = repetitions;
            this.naiveAvgLatencyMs = naiveAvgLatencyMs;
            this.optimizedAvgLatencyMs = optimizedAvgLatencyMs;
            this.latencyReductionPct = naiveAvgLatencyMs > 0
                    ? ((naiveAvgLatencyMs - optimizedAvgLatencyMs) * 100.0) / naiveAvgLatencyMs
                    : 0.0;
            this.speedupFactor = optimizedAvgLatencyMs > 0
                    ? naiveAvgLatencyMs / optimizedAvgLatencyMs
                    : 0.0;
            this.naiveTotalDpCalcs = naiveTotalDpCalcs;
            this.optimizedTotalDpCalcs = optimizedTotalDpCalcs;
            this.dpReductionPct = naiveTotalDpCalcs > 0
                    ? ((naiveTotalDpCalcs - optimizedTotalDpCalcs) * 100.0) / naiveTotalDpCalcs
                    : 0.0;
            this.eliminatedCandidates = eliminatedCandidates;
            long totalPossible = (long) dictionarySize * queriesPerRep * repetitions;
            this.eliminationPct = totalPossible > 0
                    ? (eliminatedCandidates * 100.0) / totalPossible
                    : 0.0;
            this.naivePeakDpBytes = naivePeakDpBytes;
            this.optimizedPeakDpBytes = optimizedPeakDpBytes;
            this.naiveTotalAllocatedMB = naiveTotalAllocatedMB;
            this.optimizedTotalAllocatedMB = optimizedTotalAllocatedMB;
            this.naivePeakHeapMB = naivePeakHeapMB;
            this.optimizedPeakHeapMB = optimizedPeakHeapMB;
            this.precisionAt5Naive = precisionAt5Naive;
            this.precisionAt5Optimized = precisionAt5Optimized;
            this.noMatchFalsePositives = noMatchFalsePositives;
        }
    }

    public static void main(String[] args) throws IOException {
        int[] sizes = (args.length > 0) ? parseSizes(args) : DEFAULT_SIZES;
        List<WordEntry> baseEntries = DictionaryReader.loadWords(DictionaryReader.DEFAULT_PATH);

        System.out.println("===================================================================");
        System.out.println("  AutoCorrect Benchmark — Naive (2D DP) vs Optimized (Filter+1D)");
        System.out.println("  Sizes: " + Arrays.toString(sizes));
        System.out.println("  Queries/size: " + QUERIES_PER_SIZE
                + " (" + TYPO_QUERY_COUNT + " typos + " + (QUERIES_PER_SIZE - TYPO_QUERY_COUNT) + " no-match)"
                + " | Repetitions: " + REPETITIONS + " | maxDistance: " + MAX_DISTANCE);
        System.out.println("===================================================================\n");

        // Quick global JVM warm-up so JIT compiles hot DP loops before timing
        warmUp(baseEntries);

        List<BenchmarkRow> rows = new ArrayList<>();
        for (int size : sizes) {
            BenchmarkRow row = runForSize(size, baseEntries);
            rows.add(row);
            printRow(row);
        }

        Path outDir = Path.of("benchmark_results");
        Files.createDirectories(outDir);
        writeCsv(outDir.resolve("results.csv"), rows);
        writeJson(outDir.resolve("results.json"), rows);

        System.out.println("\nSaved benchmark results to:");
        System.out.println("  - " + outDir.resolve("results.csv"));
        System.out.println("  - " + outDir.resolve("results.json"));
    }

    private static BenchmarkRow runForSize(int targetSize, List<WordEntry> baseEntries) {
        Random rng = new Random(RANDOM_SEED + targetSize);
        List<WordEntry> dictionary = buildDictionary(targetSize, baseEntries, rng);
        SearchEngine engine = new SearchEngine(dictionary);
        List<QueryCase> queries = buildQueries(dictionary, rng);

        // Per-size warm-up (not timed)
        for (int i = 0; i < Math.min(5, queries.size()); i++) {
            engine.searchNaive(queries.get(i).query, MAX_DISTANCE, TOP_K);
            engine.searchOptimized(queries.get(i).query, MAX_DISTANCE, TOP_K);
        }

        // --- Naive run ---
        long naiveStartHeap = measureUsedHeapBytes();
        long naivePeakHeap = naiveStartHeap;
        long naiveTotalNanos = 0;
        long naiveTotalDp = 0;
        long naivePeakDpBytes = 0;
        long naiveTotalAllocatedBytes = 0;
        int naiveHitsAt5 = 0;
        int typoCountTotal = 0;

        for (int r = 0; r < REPETITIONS; r++) {
            for (QueryCase qc : queries) {
                long t0 = System.nanoTime();
                SearchResult res = engine.searchNaive(qc.query, MAX_DISTANCE, TOP_K);
                long t1 = System.nanoTime();

                naiveTotalNanos += (t1 - t0);
                naiveTotalDp += res.dpCalculations;
                if (res.estimatedDpMemoryBytes > naivePeakDpBytes) {
                    naivePeakDpBytes = res.estimatedDpMemoryBytes;
                }
                naiveTotalAllocatedBytes += res.dpCalculations * res.estimatedDpMemoryBytes;

                if (r == 0 && qc.expectedWord != null) {
                    typoCountTotal++;
                    if (containsWord(res.suggestions, qc.expectedWord)) {
                        naiveHitsAt5++;
                    }
                }
            }
            long currentHeap = measureUsedHeapBytes();
            if (currentHeap > naivePeakHeap) {
                naivePeakHeap = currentHeap;
            }
        }

        // --- Optimized run ---
        long optStartHeap = measureUsedHeapBytes();
        long optPeakHeap = optStartHeap;
        long optTotalNanos = 0;
        long optTotalDp = 0;
        long optEliminated = 0;
        long optPeakDpBytes = 0;
        long optTotalAllocatedBytes = 0;
        int optHitsAt5 = 0;
        int noMatchFalsePositives = 0;

        for (int r = 0; r < REPETITIONS; r++) {
            for (QueryCase qc : queries) {
                long t0 = System.nanoTime();
                SearchResult res = engine.searchOptimized(qc.query, MAX_DISTANCE, TOP_K);
                long t1 = System.nanoTime();

                optTotalNanos += (t1 - t0);
                optTotalDp += res.dpCalculations;
                optEliminated += res.eliminatedCandidates;
                if (res.estimatedDpMemoryBytes > optPeakDpBytes) {
                    optPeakDpBytes = res.estimatedDpMemoryBytes;
                }
                optTotalAllocatedBytes += res.dpCalculations * res.estimatedDpMemoryBytes;

                if (r == 0) {
                    if (qc.expectedWord != null) {
                        if (containsWord(res.suggestions, qc.expectedWord)) {
                            optHitsAt5++;
                        }
                    } else if (!res.suggestions.isEmpty()) {
                        noMatchFalsePositives++;
                    }
                }
            }
            long currentHeap = measureUsedHeapBytes();
            if (currentHeap > optPeakHeap) {
                optPeakHeap = currentHeap;
            }
        }

        double totalQueriesExecuted = (double) REPETITIONS * queries.size();
        double naiveAvgMs = (naiveTotalNanos / totalQueriesExecuted) / 1_000_000.0;
        double optAvgMs = (optTotalNanos / totalQueriesExecuted) / 1_000_000.0;
        double bytesPerMB = 1024.0 * 1024.0;

        return new BenchmarkRow(
                dictionary.size(),
                queries.size(),
                REPETITIONS,
                naiveAvgMs,
                optAvgMs,
                naiveTotalDp,
                optTotalDp,
                optEliminated,
                naivePeakDpBytes,
                optPeakDpBytes,
                naiveTotalAllocatedBytes / bytesPerMB,
                optTotalAllocatedBytes / bytesPerMB,
                Math.max(0L, naivePeakHeap - naiveStartHeap) / bytesPerMB,
                Math.max(0L, optPeakHeap - optStartHeap) / bytesPerMB,
                typoCountTotal > 0 ? (naiveHitsAt5 * 100.0) / typoCountTotal : 0.0,
                typoCountTotal > 0 ? (optHitsAt5 * 100.0) / typoCountTotal : 0.0,
                noMatchFalsePositives);
    }

    private static List<WordEntry> buildDictionary(int targetSize, List<WordEntry> baseEntries, Random rng) {
        List<WordEntry> list = new ArrayList<>(targetSize);
        Set<String> seen = new HashSet<>();

        for (WordEntry entry : baseEntries) {
            if (list.size() >= targetSize) break;
            if (seen.add(entry.normalized)) {
                list.add(entry);
            }
        }

        // Add common English words
        for (String w : ENGLISH_WORDS) {
            if (list.size() >= targetSize) break;
            WordEntry entry = new WordEntry(w, 100 + rng.nextInt(800), "english");
            if (seen.add(entry.normalized)) {
                list.add(entry);
            }
        }

        // Fill remaining capacity with diverse realistic lengths (short, medium, long multi-word)
        int counter = 0;
        String alphabet = "abcdefghijklmnopqrstuvwxyz";
        while (list.size() < targetSize) {
            String candidate;
            String category;
            int bucket = counter % 4;

            if (bucket == 0) {
                // Synthetic city / product compound name (8..18 chars)
                String p = COMMON_PREFIXES[rng.nextInt(COMMON_PREFIXES.length)];
                String c = COMMON_CORES[rng.nextInt(COMMON_CORES.length)];
                candidate = p + c + (counter / 200 > 0 ? counter / 200 : "");
                category = "city";
            } else if (bucket == 1) {
                // Multi-word institution name (18..34 chars)
                String p = COMMON_PREFIXES[rng.nextInt(COMMON_PREFIXES.length)];
                String c = COMMON_CORES[rng.nextInt(COMMON_CORES.length)];
                String t = INSTITUTION_TYPES[rng.nextInt(INSTITUTION_TYPES.length)];
                candidate = capitalize(p) + " " + capitalize(c) + " " + t + " " + counter;
                category = "institution";
            } else if (bucket == 2) {
                // Short-to-medium tech/product term (4..12 chars)
                int len = 4 + rng.nextInt(9);
                StringBuilder sb = new StringBuilder(len);
                for (int i = 0; i < len; i++) {
                    sb.append(alphabet.charAt(rng.nextInt(alphabet.length())));
                }
                candidate = sb.toString();
                category = "product";
            } else {
                // Long English-like compound (13..24 chars)
                String w1 = ENGLISH_WORDS[rng.nextInt(ENGLISH_WORDS.length)];
                String w2 = COMMON_CORES[rng.nextInt(COMMON_CORES.length)];
                candidate = w1 + "-" + w2 + (counter % 97);
                category = "english";
            }

            counter++;
            String key = candidate.toLowerCase(Locale.ROOT);
            if (seen.add(key)) {
                list.add(new WordEntry(candidate, 50 + rng.nextInt(950), category));
            }
        }

        return list;
    }

    private static List<QueryCase> buildQueries(List<WordEntry> dictionary, Random rng) {
        List<QueryCase> queries = new ArrayList<>(QUERIES_PER_SIZE);

        // 85 typo queries (1 or 2 random edits: insertion, deletion, or substitution)
        for (int i = 0; i < TYPO_QUERY_COUNT; i++) {
            WordEntry target = dictionary.get(rng.nextInt(dictionary.size()));
            int edits = (i % 3 == 0) ? 2 : 1; // mix of 1-edit and 2-edit typos
            String typo = introduceTypos(target.normalized, edits, rng);
            queries.add(new QueryCase(typo, target.word));
        }

        // 15 no-match queries
        int noMatchCount = QUERIES_PER_SIZE - TYPO_QUERY_COUNT;
        for (int i = 0; i < noMatchCount; i++) {
            String base = NO_MATCH_QUERIES[i % NO_MATCH_QUERIES.length];
            queries.add(new QueryCase(base, null));
        }

        Collections.shuffle(queries, rng);
        return queries;
    }

    private static String introduceTypos(String word, int edits, Random rng) {
        String alphabet = "abcdefghijklmnopqrstuvwxyz";
        StringBuilder sb = new StringBuilder(word);

        for (int e = 0; e < edits; e++) {
            int op = rng.nextInt(3); // 0=insert, 1=delete, 2=substitute
            if (op == 0 || sb.length() <= 3) {
                int pos = rng.nextInt(sb.length() + 1);
                sb.insert(pos, alphabet.charAt(rng.nextInt(alphabet.length())));
            } else if (op == 1) {
                int pos = rng.nextInt(sb.length());
                sb.deleteCharAt(pos);
            } else {
                int pos = rng.nextInt(sb.length());
                char current = sb.charAt(pos);
                char replacement = alphabet.charAt(rng.nextInt(alphabet.length()));
                if (replacement == current) {
                    replacement = (char) ('a' + ((current - 'a' + 1) % 26));
                }
                sb.setCharAt(pos, replacement);
            }
        }
        return sb.toString();
    }

    private static boolean containsWord(List<Suggestion> suggestions, String expectedWord) {
        for (Suggestion s : suggestions) {
            if (s.word.equalsIgnoreCase(expectedWord)) {
                return true;
            }
        }
        return false;
    }

    private static void warmUp(List<WordEntry> baseEntries) {
        SearchEngine warmEngine = new SearchEngine(baseEntries);
        for (int i = 0; i < 50; i++) {
            warmEngine.searchNaive("bengalor", MAX_DISTANCE, TOP_K);
            warmEngine.searchOptimized("bengalor", MAX_DISTANCE, TOP_K);
            warmEngine.searchNaive("iit bomby", MAX_DISTANCE, TOP_K);
            warmEngine.searchOptimized("iit bomby", MAX_DISTANCE, TOP_K);
        }
    }

    private static long measureUsedHeapBytes() {
        Runtime rt = Runtime.getRuntime();
        return rt.totalMemory() - rt.freeMemory();
    }

    private static String capitalize(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static int[] parseSizes(String[] args) {
        int[] parsed = new int[args.length];
        for (int i = 0; i < args.length; i++) {
            parsed[i] = Integer.parseInt(args[i].trim());
        }
        return parsed;
    }

    private static void printRow(BenchmarkRow r) {
        System.out.printf(Locale.ROOT,
                "Dictionary Size: %,d%n"
                        + "  Avg Latency/Query: Naive = %.3f ms | Optimized = %.3f ms (%.1f%% faster, %.2fx speedup)%n"
                        + "  Total DP Calcs:    Naive = %,d | Optimized = %,d (%.1f%% fewer)%n"
                        + "  Eliminated:        %,d (%.1f%% of all candidates)%n"
                        + "  Peak Single DP:    Naive = %.0f B | Optimized = %.0f B%n"
                        + "  Cumulative DP Mem: Naive = %.2f MB | Optimized = %.2f MB%n"
                        + "  Measured Heap Δ:   Naive = %.2f MB | Optimized = %.2f MB%n"
                        + "  Precision@5:       Naive = %.1f%% | Optimized = %.1f%% | No-match FPs = %d%n%n",
                r.dictionarySize,
                r.naiveAvgLatencyMs, r.optimizedAvgLatencyMs, r.latencyReductionPct, r.speedupFactor,
                r.naiveTotalDpCalcs, r.optimizedTotalDpCalcs, r.dpReductionPct,
                r.eliminatedCandidates, r.eliminationPct,
                r.naivePeakDpBytes, r.optimizedPeakDpBytes,
                r.naiveTotalAllocatedMB, r.optimizedTotalAllocatedMB,
                r.naivePeakHeapMB, r.optimizedPeakHeapMB,
                r.precisionAt5Naive, r.precisionAt5Optimized, r.noMatchFalsePositives);
    }

    private static void writeCsv(Path path, List<BenchmarkRow> rows) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("dictionary_size,queries_per_rep,repetitions,")
                .append("naive_avg_latency_ms,optimized_avg_latency_ms,latency_reduction_pct,speedup_factor,")
                .append("naive_total_dp_calcs,optimized_total_dp_calcs,dp_reduction_pct,")
                .append("eliminated_candidates,elimination_pct,")
                .append("naive_peak_dp_bytes,optimized_peak_dp_bytes,")
                .append("naive_cumulative_dp_mb,optimized_cumulative_dp_mb,")
                .append("naive_peak_heap_mb,optimized_peak_heap_mb,")
                .append("precision_at_5_naive,precision_at_5_optimized,no_match_false_positives\n");

        for (BenchmarkRow r : rows) {
            sb.append(String.format(Locale.ROOT,
                    "%d,%d,%d,%.4f,%.4f,%.2f,%.2f,%d,%d,%.2f,%d,%.2f,%.0f,%.0f,%.2f,%.2f,%.2f,%.2f,%.2f,%.2f,%d\n",
                    r.dictionarySize, r.queriesPerRep, r.repetitions,
                    r.naiveAvgLatencyMs, r.optimizedAvgLatencyMs, r.latencyReductionPct, r.speedupFactor,
                    r.naiveTotalDpCalcs, r.optimizedTotalDpCalcs, r.dpReductionPct,
                    r.eliminatedCandidates, r.eliminationPct,
                    r.naivePeakDpBytes, r.optimizedPeakDpBytes,
                    r.naiveTotalAllocatedMB, r.optimizedTotalAllocatedMB,
                    r.naivePeakHeapMB, r.optimizedPeakHeapMB,
                    r.precisionAt5Naive, r.precisionAt5Optimized, r.noMatchFalsePositives));
        }

        Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
    }

    private static void writeJson(Path path, List<BenchmarkRow> rows) throws IOException {
        StringBuilder sb = new StringBuilder();
        sb.append("{\n  \"config\": {\n")
                .append("    \"queriesPerSize\": ").append(QUERIES_PER_SIZE).append(",\n")
                .append("    \"typoQueries\": ").append(TYPO_QUERY_COUNT).append(",\n")
                .append("    \"noMatchQueries\": ").append(QUERIES_PER_SIZE - TYPO_QUERY_COUNT).append(",\n")
                .append("    \"repetitions\": ").append(REPETITIONS).append(",\n")
                .append("    \"maxDistance\": ").append(MAX_DISTANCE).append(",\n")
                .append("    \"topK\": ").append(TOP_K).append("\n")
                .append("  },\n  \"results\": [\n");

        for (int i = 0; i < rows.size(); i++) {
            BenchmarkRow r = rows.get(i);
            sb.append(String.format(Locale.ROOT,
                    "    {\n"
                            + "      \"dictionarySize\": %d,\n"
                            + "      \"naiveAvgLatencyMs\": %.4f,\n"
                            + "      \"optimizedAvgLatencyMs\": %.4f,\n"
                            + "      \"latencyReductionPct\": %.2f,\n"
                            + "      \"speedupFactor\": %.2f,\n"
                            + "      \"naiveTotalDpCalcs\": %d,\n"
                            + "      \"optimizedTotalDpCalcs\": %d,\n"
                            + "      \"dpReductionPct\": %.2f,\n"
                            + "      \"eliminatedCandidates\": %d,\n"
                            + "      \"eliminationPct\": %.2f,\n"
                            + "      \"naivePeakDpBytes\": %.0f,\n"
                            + "      \"optimizedPeakDpBytes\": %.0f,\n"
                            + "      \"naiveCumulativeDpMB\": %.2f,\n"
                            + "      \"optimizedCumulativeDpMB\": %.2f,\n"
                            + "      \"naivePeakHeapMB\": %.2f,\n"
                            + "      \"optimizedPeakHeapMB\": %.2f,\n"
                            + "      \"precisionAt5Naive\": %.2f,\n"
                            + "      \"precisionAt5Optimized\": %.2f,\n"
                            + "      \"noMatchFalsePositives\": %d\n"
                            + "    }%s\n",
                    r.dictionarySize,
                    r.naiveAvgLatencyMs, r.optimizedAvgLatencyMs, r.latencyReductionPct, r.speedupFactor,
                    r.naiveTotalDpCalcs, r.optimizedTotalDpCalcs, r.dpReductionPct,
                    r.eliminatedCandidates, r.eliminationPct,
                    r.naivePeakDpBytes, r.optimizedPeakDpBytes,
                    r.naiveTotalAllocatedMB, r.optimizedTotalAllocatedMB,
                    r.naivePeakHeapMB, r.optimizedPeakHeapMB,
                    r.precisionAt5Naive, r.precisionAt5Optimized, r.noMatchFalsePositives,
                    (i < rows.size() - 1) ? "," : ""));
        }

        sb.append("  ]\n}\n");
        Files.writeString(path, sb.toString(), StandardCharsets.UTF_8);
    }
}
