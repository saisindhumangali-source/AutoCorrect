import java.io.IOException;
import java.util.List;
import java.util.Locale;
import java.util.Scanner;

/**
 * Terminal CLI for Milestone 1 testing of the Online Form Validator AutoCorrect engine.
 * Supports one-shot query via args or an interactive REPL.
 */
public class Main {

    public static void main(String[] args) {
        SearchEngine engine;
        try {
            engine = SearchEngine.fromFile(DictionaryReader.DEFAULT_PATH);
        } catch (IOException e) {
            System.err.println("Failed to load dictionary: " + e.getMessage());
            System.exit(1);
            return;
        }

        // One-shot mode: java -cp out Main bengalor
        if (args.length > 0) {
            String query = String.join(" ", args);
            printComparison(engine, query, SearchEngine.DEFAULT_MAX_DISTANCE, SearchEngine.DEFAULT_LIMIT);
            return;
        }

        System.out.println("===================================================");
        System.out.println("  Online Form Validator — AutoCorrect CLI (v1.0)");
        System.out.println("  Dictionary entries loaded: " + engine.getDictionarySize());
        System.out.println("===================================================");
        System.out.println("Commands:");
        System.out.println("  :mode optimized | naive | compare   (default: compare)");
        System.out.println("  :dist <0..5>                        (default: 2)");
        System.out.println("  :stats                              (show dictionary info)");
        System.out.println("  :quit                               (exit)");
        System.out.println("Try typing: bengalor, hyderbad, iit bomby, standford university\n");

        String mode = "compare";
        int maxDistance = SearchEngine.DEFAULT_MAX_DISTANCE;
        int limit = SearchEngine.DEFAULT_LIMIT;

        try (Scanner scanner = new Scanner(System.in)) {
            while (true) {
                System.out.print("[" + mode + ", T=" + maxDistance + "] > ");
                if (!scanner.hasNextLine()) {
                    break;
                }

                String input = scanner.nextLine().trim();
                if (input.isEmpty()) {
                    continue;
                }

                String lower = input.toLowerCase(Locale.ROOT);
                if (lower.equals(":quit") || lower.equals(":exit")) {
                    System.out.println("Goodbye.");
                    break;
                }
                if (lower.equals(":stats")) {
                    System.out.println("Entries loaded: " + engine.getDictionarySize());
                    continue;
                }
                if (lower.startsWith(":mode ")) {
                    String nextMode = lower.substring(6).trim();
                    if (nextMode.equals("optimized") || nextMode.equals("naive") || nextMode.equals("compare")) {
                        mode = nextMode;
                        System.out.println("Mode set to: " + mode);
                    } else {
                        System.out.println("Unknown mode. Use: optimized, naive, or compare.");
                    }
                    continue;
                }
                if (lower.startsWith(":dist ")) {
                    try {
                        int parsed = Integer.parseInt(lower.substring(6).trim());
                        if (parsed < 0 || parsed > 5) {
                            System.out.println("Please choose maxDistance between 0 and 5.");
                        } else {
                            maxDistance = parsed;
                            System.out.println("maxDistance set to: " + maxDistance);
                        }
                    } catch (NumberFormatException e) {
                        System.out.println("Invalid integer for :dist.");
                    }
                    continue;
                }

                switch (mode) {
                    case "naive":
                        printResult(engine.searchNaive(input, maxDistance, limit));
                        break;
                    case "optimized":
                        printResult(engine.searchOptimized(input, maxDistance, limit));
                        break;
                    default:
                        printComparison(engine, input, maxDistance, limit);
                        break;
                }
                System.out.println();
            }
        }
    }

    private static void printComparison(SearchEngine engine, String query, int maxDistance, int limit) {
        SearchResult naive = engine.searchNaive(query, maxDistance, limit);
        SearchResult optimized = engine.searchOptimized(query, maxDistance, limit);

        printSuggestions(optimized);
        System.out.println("\nComparison (Naive vs Optimized):");
        System.out.printf(
                "  Naive:     DP calcs=%d, eliminated=%d, latency=%.4f ms, peak DP bytes=%d%n",
                naive.dpCalculations, naive.eliminatedCandidates, naive.latencyMs, naive.estimatedDpMemoryBytes);
        System.out.printf(
                "  Optimized: DP calcs=%d, eliminated=%d, latency=%.4f ms, peak DP bytes=%d%n",
                optimized.dpCalculations,
                optimized.eliminatedCandidates,
                optimized.latencyMs,
                optimized.estimatedDpMemoryBytes);
    }

    private static void printResult(SearchResult result) {
        printSuggestions(result);
        System.out.printf(
                "%nMetrics [%s]: DP calcs=%d, eliminated=%d, latency=%.4f ms, peak DP bytes=%d%n",
                result.mode,
                result.dpCalculations,
                result.eliminatedCandidates,
                result.latencyMs,
                result.estimatedDpMemoryBytes);
    }

    private static void printSuggestions(SearchResult result) {
        System.out.println("Query: \"" + result.query + "\" (maxDistance=" + result.maxDistance + ")");

        if (result.exactMatch) {
            System.out.println("Status: Valid entry (" + result.suggestions.get(0).word + ")");
        } else if (result.didYouMean != null) {
            System.out.println("Did you mean: " + result.didYouMean + "?");
        } else {
            System.out.println("No suitable suggestions found.");
            return;
        }

        List<Suggestion> suggestions = result.suggestions;
        System.out.println("Suggestions:");
        for (int i = 0; i < suggestions.size(); i++) {
            Suggestion s = suggestions.get(i);
            System.out.printf(
                    "  %d. %s [%s] — distance: %d, frequency: %d%n",
                    i + 1, s.word, s.category, s.editDistance, s.frequency);
        }
    }
}
