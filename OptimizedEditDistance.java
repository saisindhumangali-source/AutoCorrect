public class OptimizedEditDistance {

    public static int calculate(String word1, String word2) {

        int m = word1.length();
        int n = word2.length();

        // Previous row
        int[] previous = new int[n + 1];

        // Current row
        int[] current = new int[n + 1];

        // Initialize first row
        for (int j = 0; j <= n; j++) {
            previous[j] = j;
        }

        // Calculate remaining rows
        for (int i = 1; i <= m; i++) {

            current[0] = i;

            for (int j = 1; j <= n; j++) {

                if (word1.charAt(i - 1) == word2.charAt(j - 1)) {

                    current[j] = previous[j - 1];

                } else {

                    int deletion = previous[j] + 1;

                    int insertion = current[j - 1] + 1;

                    int substitution = previous[j - 1] + 1;

                    current[j] = Math.min(
                        deletion,
                        Math.min(insertion, substitution)
                    );
                }
            }

            // Swap rows
            int[] temp = previous;
            previous = current;
            current = temp;
        }

        return previous[n];
    }
}
