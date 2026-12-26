import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * Form-validator spelling correction engine supporting both:
 *  - Naive mode:     Full dictionary scan with 2D DP.
 *  - Optimized mode: Length-based candidate pruning (|m - n| <= T) with rolling-row DP.
 *
 * Returns ranked suggestions and a "Did you mean?" recommendation without silently
 * auto-correcting the user's input.
 */
public class SearchEngine {

    public static final int DEFAULT_MAX_DISTANCE = 2;
    public static final int DEFAULT_LIMIT = 5;

    private static final Comparator<Suggestion> SUGGESTION_ORDER = Comparator
            .comparingInt((Suggestion s) -> s.editDistance)
            .thenComparingInt((Suggestion s) -> -s.frequency)
            .thenComparing(s -> s.word.toLowerCase(Locale.ROOT));

    private final List<WordEntry> dictionary;

    public SearchEngine(List<WordEntry> dictionary) {
        if (dictionary == null) {
            throw new IllegalArgumentException("Dictionary must not be null.");
        }
        this.dictionary = Collections.unmodifiableList(new ArrayList<>(dictionary));
    }

    public static SearchEngine fromFile(String path) throws IOException {
        return new SearchEngine(DictionaryReader.loadWords(path));
    }

    public static SearchEngine fromFile(Path path) throws IOException {
        return new SearchEngine(DictionaryReader.loadWords(path));
    }

    public int getDictionarySize() {
        return dictionary.size();
    }

    public List<WordEntry> getDictionary() {
        return dictionary;
    }

    public SearchResult search(String query) {
        return searchOptimized(query, DEFAULT_MAX_DISTANCE, DEFAULT_LIMIT);
    }

    public SearchResult search(String query, int maxDistance, int limit, boolean useOptimized) {
        return useOptimized
                ? searchOptimized(query, maxDistance, limit)
                : searchNaive(query, maxDistance, limit);
    }

    public SearchResult searchNaive(String query, int maxDistance, int limit) {
        return executeSearch(query, maxDistance, limit, false);
    }

    public SearchResult searchOptimized(String query, int maxDistance, int limit) {
        return executeSearch(query, maxDistance, limit, true);
    }

    private SearchResult executeSearch(
            String rawQuery,
            int maxDistance,
            int limit,
            boolean useOptimized) {

        if (maxDistance < 0) {
            throw new IllegalArgumentException("maxDistance must be >= 0: " + maxDistance);
        }
        if (limit < 0) {
            throw new IllegalArgumentException("limit must be >= 0: " + limit);
        }

        String mode = useOptimized ? "optimized" : "naive";
        String query = (rawQuery == null) ? "" : rawQuery.trim();
        String normalizedQuery = query.toLowerCase(Locale.ROOT);

        if (normalizedQuery.isEmpty() || limit == 0) {
            return new SearchResult(
                    query,
                    mode,
                    maxDistance,
                    dictionary.size(),
                    false,
                    null,
                    Collections.emptyList(),
                    0,
                    0,
                    0.0,
                    0L);
        }

        int queryLength = normalizedQuery.length();
        List<Suggestion> candidates = new ArrayList<>();
        long dpCalculations = 0;
        long eliminatedCandidates = 0;
        long peakDpMemoryBytes = 0;

        long startNanos = System.nanoTime();

        for (WordEntry entry : dictionary) {
            int wordLength = entry.normalized.length();

            if (useOptimized && Math.abs(queryLength - wordLength) > maxDistance) {
                eliminatedCandidates++;
                continue;
            }

            int distance;
            long callMemoryBytes;

            if (useOptimized) {
                distance = OptimizedEditDistance.calculate(normalizedQuery, entry.normalized);
                int minLength = Math.min(queryLength, wordLength);
                callMemoryBytes = 2L * (minLength + 1) * Integer.BYTES;
            } else {
                distance = EditDistance.calculate(normalizedQuery, entry.normalized);
                callMemoryBytes = (long) (queryLength + 1) * (wordLength + 1) * Integer.BYTES;
            }

            dpCalculations++;
            if (callMemoryBytes > peakDpMemoryBytes) {
                peakDpMemoryBytes = callMemoryBytes;
            }

            if (distance <= maxDistance) {
                candidates.add(new Suggestion(entry.word, entry.category, distance, entry.frequency));
            }
        }

        candidates.sort(SUGGESTION_ORDER);

        int resultCount = Math.min(limit, candidates.size());
        List<Suggestion> topSuggestions = new ArrayList<>(candidates.subList(0, resultCount));

        long endNanos = System.nanoTime();
        double latencyMs = (endNanos - startNanos) / 1_000_000.0;

        boolean exactMatch = !topSuggestions.isEmpty() && topSuggestions.get(0).editDistance == 0;
        String didYouMean = (!exactMatch && !topSuggestions.isEmpty())
                ? topSuggestions.get(0).word
                : null;

        return new SearchResult(
                query,
                mode,
                maxDistance,
                dictionary.size(),
                exactMatch,
                didYouMean,
                topSuggestions,
                dpCalculations,
                eliminatedCandidates,
                latencyMs,
                peakDpMemoryBytes);
    }
}
