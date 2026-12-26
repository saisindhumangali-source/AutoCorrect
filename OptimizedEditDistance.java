/**
 * Space-optimized Levenshtein Edit Distance using two rolling 1D rows.
 * Always allocates rows along the shorter string to guarantee O(min(m, n)) space.
 *
 * Time Complexity:  O(m * n)
 * Space Complexity: O(min(m, n))
 */
public class OptimizedEditDistance {

    public static int calculate(String word1, String word2) {
        if (word1 == null || word2 == null) {
            throw new IllegalArgumentException("Input strings must not be null.");
        }

        // Ensure word2 is the shorter string so row size is min(m, n) + 1
        if (word1.length() < word2.length()) {
            String swap = word1;
            word1 = word2;
            word2 = swap;
        }

        int m = word1.length();
        int n = word2.length();

        if (n == 0) {
            return m;
        }

        int[] previous = new int[n + 1];
        int[] current = new int[n + 1];

        for (int j = 0; j <= n; j++) {
            previous[j] = j;
        }

        for (int i = 1; i <= m; i++) {
            current[0] = i;
            char c1 = word1.charAt(i - 1);

            for (int j = 1; j <= n; j++) {
                if (c1 == word2.charAt(j - 1)) {
                    current[j] = previous[j - 1];
                } else {
                    int deletion = previous[j] + 1;
                    int insertion = current[j - 1] + 1;
                    int substitution = previous[j - 1] + 1;
                    current[j] = Math.min(deletion, Math.min(insertion, substitution));
                }
            }

            // Swap row references instead of copying arrays
            int[] temp = previous;
            previous = current;
            current = temp;
        }

        return previous[n];
    }
}
