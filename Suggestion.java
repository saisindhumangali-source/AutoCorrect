/**
 * Represents a single ranked correction suggestion returned by SearchEngine.
 */
public class Suggestion {

    public final String word;
    public final String category;
    public final int editDistance;
    public final int frequency;

    public Suggestion(String word, String category, int editDistance, int frequency) {
        this.word = word;
        this.category = category;
        this.editDistance = editDistance;
        this.frequency = frequency;
    }

    @Override
    public String toString() {
        return word + " [" + category + "] (distance=" + editDistance + ", freq=" + frequency + ")";
    }
}
