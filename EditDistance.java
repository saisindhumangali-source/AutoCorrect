/**
 * Standard Levenshtein Edit Distance using a full 2D Dynamic Programming table.
 * Time Complexity:  O(m * n)
 * Space Complexity: O(m * n)
 */
public class EditDistance {

    public static int calculate(String word1, String word2) {
        if (word1 == null || word2 == null) {
            throw new IllegalArgumentException("Input strings must not be null.");
        }

        int m = word1.length();
        int n = word2.length();

        if (m == 0) {
            return n;
        }
        if (n == 0) {
            return m;
        }

        int[][] dp = new int[m + 1][n + 1];

        // Cost of transforming prefix of word1 into empty string (all deletions)
        for (int i = 0; i <= m; i++) {
            dp[i][0] = i;
        }

        // Cost of transforming empty string into prefix of word2 (all insertions)
        for (int j = 0; j <= n; j++) {
            dp[0][j] = j;
        }

        for (int i = 1; i <= m; i++) {
            char c1 = word1.charAt(i - 1);
            for (int j = 1; j <= n; j++) {
                if (c1 == word2.charAt(j - 1)) {
                    dp[i][j] = dp[i - 1][j - 1];
                } else {
                    int deletion = dp[i - 1][j] + 1;
                    int insertion = dp[i][j - 1] + 1;
                    int substitution = dp[i - 1][j - 1] + 1;
                    dp[i][j] = Math.min(deletion, Math.min(insertion, substitution));
                }
            }
        }

        return dp[m][n];
    }
}
