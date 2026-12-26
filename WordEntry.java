import java.util.Locale;

/**
 * Represents a valid vocabulary entry in the form-validator dictionary.
 */
public class WordEntry {

    public final String word;
    public final String normalized;
    public final int frequency;
    public final String category;

    public WordEntry(String word, int frequency) {
        this(word, frequency, "general");
    }

    public WordEntry(String word, int frequency, String category) {
        if (word == null || word.trim().isEmpty()) {
            throw new IllegalArgumentException("Word must not be null or blank.");
        }
        if (frequency < 0) {
            throw new IllegalArgumentException("Frequency must be non-negative: " + frequency);
        }
        this.word = word.trim();
        this.normalized = this.word.toLowerCase(Locale.ROOT);
        this.frequency = frequency;
        this.category = (category == null || category.trim().isEmpty())
                ? "general"
                : category.trim().toLowerCase(Locale.ROOT);
    }

    @Override
    public String toString() {
        return word + " (" + category + ", freq=" + frequency + ")";
    }
}
