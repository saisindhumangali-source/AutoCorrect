import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Minimal, dependency-free JSON serializer for the AutoCorrect REST API.
 */
public class JsonUtil {

    public static String escape(String value) {
        if (value == null) {
            return "null";
        }
        StringBuilder sb = new StringBuilder(value.length() + 2);
        sb.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"':  sb.append("\\\""); break;
                case '\\': sb.append("\\\\"); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
            }
        }
        sb.append('"');
        return sb.toString();
    }

    public static String error(String message) {
        return "{\"error\":" + escape(message) + "}";
    }

    public static String health(int dictionarySize) {
        return "{\"status\":\"ok\",\"dictionarySize\":" + dictionarySize + "}";
    }

    public static String stats(int dictionarySize, Map<String, Integer> categoryCounts, List<String> examples) {
        StringBuilder sb = new StringBuilder();
        sb.append("{\"dictionarySize\":").append(dictionarySize);
        sb.append(",\"categories\":{");
        int i = 0;
        for (Map.Entry<String, Integer> entry : categoryCounts.entrySet()) {
            if (i++ > 0) sb.append(',');
            sb.append(escape(entry.getKey())).append(':').append(entry.getValue());
        }
        sb.append("},\"examples\":[");
        for (int j = 0; j < examples.size(); j++) {
            if (j > 0) sb.append(',');
            sb.append(escape(examples.get(j)));
        }
        sb.append("]}");
        return sb.toString();
    }

    public static String suggestion(Suggestion s) {
        return "{"
                + "\"word\":" + escape(s.word)
                + ",\"category\":" + escape(s.category)
                + ",\"editDistance\":" + s.editDistance
                + ",\"frequency\":" + s.frequency
                + "}";
    }

    public static String searchResult(SearchResult r) {
        StringBuilder sb = new StringBuilder();
        sb.append('{');
        sb.append("\"query\":").append(escape(r.query));
        sb.append(",\"mode\":").append(escape(r.mode));
        sb.append(",\"maxDistance\":").append(r.maxDistance);
        sb.append(",\"dictionarySize\":").append(r.dictionarySize);
        sb.append(",\"exactMatch\":").append(r.exactMatch);
        sb.append(",\"didYouMean\":").append(r.didYouMean == null ? "null" : escape(r.didYouMean));
        sb.append(",\"suggestions\":[");
        for (int i = 0; i < r.suggestions.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(suggestion(r.suggestions.get(i)));
        }
        sb.append("],\"metrics\":{");
        sb.append("\"dpCalculations\":").append(r.dpCalculations);
        sb.append(",\"eliminatedCandidates\":").append(r.eliminatedCandidates);
        sb.append(",\"latencyMs\":").append(formatDouble(r.latencyMs, 4));
        sb.append(",\"estimatedDpMemoryBytes\":").append(r.estimatedDpMemoryBytes);
        sb.append("}}");
        return sb.toString();
    }

    public static String compareResult(SearchResult naive, SearchResult optimized) {
        double eliminationPct = naive.dictionarySize > 0
                ? (optimized.eliminatedCandidates * 100.0) / naive.dictionarySize
                : 0.0;
        double dpReductionPct = naive.dpCalculations > 0
                ? ((naive.dpCalculations - optimized.dpCalculations) * 100.0) / naive.dpCalculations
                : 0.0;
        double memoryFactor = optimized.estimatedDpMemoryBytes > 0
                ? (double) naive.estimatedDpMemoryBytes / optimized.estimatedDpMemoryBytes
                : 0.0;

        return "{"
                + "\"query\":" + escape(optimized.query)
                + ",\"maxDistance\":" + optimized.maxDistance
                + ",\"dictionarySize\":" + optimized.dictionarySize
                + ",\"exactMatch\":" + optimized.exactMatch
                + ",\"didYouMean\":" + (optimized.didYouMean == null ? "null" : escape(optimized.didYouMean))
                + ",\"suggestions\":" + suggestionsArray(optimized.suggestions)
                + ",\"naive\":" + searchResult(naive)
                + ",\"optimized\":" + searchResult(optimized)
                + ",\"summary\":{"
                + "\"candidatesEliminated\":" + optimized.eliminatedCandidates
                + ",\"eliminationPercent\":" + formatDouble(eliminationPct, 2)
                + ",\"dpReductionPercent\":" + formatDouble(dpReductionPct, 2)
                + ",\"memoryReductionFactor\":" + formatDouble(memoryFactor, 2)
                + "}}";
    }

    private static String suggestionsArray(List<Suggestion> list) {
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (int i = 0; i < list.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(suggestion(list.get(i)));
        }
        sb.append(']');
        return sb.toString();
    }

    private static String formatDouble(double value, int decimals) {
        if (Double.isNaN(value) || Double.isInfinite(value)) {
            return "0";
        }
        return String.format(Locale.ROOT, "%." + decimals + "f", value);
    }
}
