import java.util.List;
import java.util.ArrayList;

public class SearchEngine {

    public static void search(String query) {

        // Step 1: Load dictionary
        List<WordEntry> words;

        try {
            words = DictionaryReader.loadWords();
        } catch (Exception e) {
            System.out.println("Unable to load dictionary.");
            return;
        }

        int threshold = 2;

        // Step 2: Store filtered words and their distances
        List<WordEntry> candidates = new ArrayList<>();
        List<Integer> distances = new ArrayList<>();

        // Step 3: Candidate filtering and edit distance
        for (WordEntry entry : words) {

            if (Math.abs(query.length() - entry.word.length()) > threshold) {
                continue;
            }

            int distance = EditDistance.calculate(query, entry.word);

            if (distance <= threshold) {
                candidates.add(entry);
                distances.add(distance);
            }
        }

        // Step 4: Sort by distance and frequency
        for (int i = 0; i < candidates.size(); i++) {

            for (int j = 0; j < candidates.size() - i - 1; j++) {

                if (distances.get(j) > distances.get(j + 1) ||
                    (distances.get(j).equals(distances.get(j + 1)) &&
                     candidates.get(j).frequency < candidates.get(j + 1).frequency)) {

                    int tempDistance = distances.get(j);
                    distances.set(j, distances.get(j + 1));
                    distances.set(j + 1, tempDistance);

                    WordEntry tempWord = candidates.get(j);
                    candidates.set(j, candidates.get(j + 1));
                    candidates.set(j + 1, tempWord);
                }
            }
        }

        // Step 5: Display suggestions
        System.out.println("Search query: " + query);
        System.out.println("\nRanked Suggestions:");

        if (candidates.isEmpty()) {
            System.out.println("No suitable suggestions found.");
            return;
        }

        int limit = Math.min(5, candidates.size());

        for (int i = 0; i < limit; i++) {

            System.out.println(
                (i + 1) + ". " + candidates.get(i).word
                + " - Distance: " + distances.get(i)
                + " - Frequency: " + candidates.get(i).frequency
            );
        }
    }
}
