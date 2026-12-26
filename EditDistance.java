public class EditDistance {

    public static int calculate(String word1, String word2) {

        int m = word1.length();
        int n = word2.length();

        int[][] dp = new int[m + 1][n + 1];

        // Initialize first column
        for (int i = 0; i <= m; i++) {
            dp[i][0] = i;
        }

        // Initialize first row
        for (int j = 0; j <= n; j++) {
            dp[0][j] = j;
        }

        // Calculate remaining DP cells
        for (int i = 1; i <= m; i++) {

            for (int j = 1; j <= n; j++) {

                if (word1.charAt(i - 1) == word2.charAt(j - 1)) {

                    dp[i][j] = dp[i - 1][j - 1];

                } else {

                    int deletion = dp[i - 1][j] + 1;

                    int insertion = dp[i][j - 1] + 1;

                    int substitution = dp[i - 1][j - 1] + 1;

                    dp[i][j] = Math.min(
                            deletion,
                            Math.min(insertion, substitution)
                    );
                }
            }
        }
        return dp[m][n];
    }
}