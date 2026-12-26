import java.util.Collections;
import java.util.List;

/**
 * Structured response from a single SearchEngine query, including suggestions and metrics.
 */
public class SearchResult {

    public final String query;
    public final String mode;
    public final int maxDistance;
    public final int dictionarySize;
    public final boolean exactMatch;
    public final String didYouMean;
    public final List<Suggestion> suggestions;
    public final long dpCalculations;
    public final long eliminatedCandidates;
    public final double latencyMs;
    public final long estimatedDpMemoryBytes;

    public SearchResult(
            String query,
            String mode,
            int maxDistance,
            int dictionarySize,
            boolean exactMatch,
            String didYouMean,
            List<Suggestion> suggestions,
            long dpCalculations,
            long eliminatedCandidates,
            double latencyMs,
            long estimatedDpMemoryBytes) {
        this.query = query;
        this.mode = mode;
        this.maxDistance = maxDistance;
        this.dictionarySize = dictionarySize;
        this.exactMatch = exactMatch;
        this.didYouMean = didYouMean;
        this.suggestions = Collections.unmodifiableList(suggestions);
        this.dpCalculations = dpCalculations;
        this.eliminatedCandidates = eliminatedCandidates;
        this.latencyMs = latencyMs;
        this.estimatedDpMemoryBytes = estimatedDpMemoryBytes;
    }
}
