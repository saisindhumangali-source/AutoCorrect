import java.util.ArrayList;
import java.util.List;

public class Benchmark {

    public static void main(String[] args) {

        int[] dictionarySizes = {1000, 10000, 50000, 100000, 500000};

        int numberOfQueries = 100;
        int repetitions = 5;
        int threshold = 2;

        for (int dictionarySize : dictionarySizes) {

            System.out.println("\n================================");
            System.out.println("DICTIONARY SIZE: " + dictionarySize);
            System.out.println("================================");

            // Step 1: Generate dictionary
            List<String> dictionary = new ArrayList<>();

            for (int i = 0; i < dictionarySize; i++) {
                dictionary.add(generateWord(i));
            }

            // Step 2: Generate queries
            List<String> queries = new ArrayList<>();

            for (int i = 0; i < numberOfQueries; i++) {
                queries.add(generateWord(i * 7) + "x");
            }

            // Step 3: Find maximum query length
            int maxQueryLength = 0;

            for (String query : queries) {
                maxQueryLength = Math.max(
                        maxQueryLength,
                        query.length()
                );
            }

            // Step 4: Find maximum dictionary word length
            int maxWordLength = 0;

            for (String word : dictionary) {
                maxWordLength = Math.max(
                        maxWordLength,
                        word.length()
                );
            }

            // Step 5: Estimate DP auxiliary memory
            // Normal DP uses one 2D integer array.
            long normalMemory =
                    4L * (maxQueryLength + 1) * (maxWordLength + 1);

            // Optimized DP uses two integer arrays.
            long optimizedMemory =
                    8L * (maxWordLength + 1);

            // Step 6: Initialize benchmark variables
            long normalTotalTime = 0;
            long optimizedTotalTime = 0;

            long normalCalculations = 0;
            long optimizedCalculations = 0;

            long eliminatedCandidates = 0;

            // Step 7: Repeat benchmark five times
            for (int r = 0; r < repetitions; r++) {

                // Normal DP benchmark
                long start = System.nanoTime();

                for (String query : queries) {

                    for (String word : dictionary) {

                        EditDistance.calculate(query, word);

                        normalCalculations++;
                    }
                }

                long end = System.nanoTime();

                normalTotalTime += end - start;

                // Optimized DP benchmark
                start = System.nanoTime();

                for (String query : queries) {

                    for (String word : dictionary) {

                        // Candidate length filtering
                        if (Math.abs(
                                query.length() - word.length()
                        ) > threshold) {

                            eliminatedCandidates++;
                            continue;
                        }

                        OptimizedEditDistance.calculate(
                                query,
                                word
                        );

                        optimizedCalculations++;
                    }
                }

                end = System.nanoTime();

                optimizedTotalTime += end - start;
            }

            // Step 8: Calculate average execution time
            double normalAverage =
                    normalTotalTime / (double) repetitions / 1_000_000;

            double optimizedAverage =
                    optimizedTotalTime / (double) repetitions / 1_000_000;

            // Step 9: Display benchmark results
            System.out.println("Queries per repetition: " + numberOfQueries);
            System.out.println("Repetitions: " + repetitions);

            System.out.println("\nNormal DP:");

            System.out.println(
                    "Average Time: " + normalAverage + " ms"
            );

            System.out.println(
                    "DP Calculations: " + normalCalculations
            );

            System.out.println("\nOptimized DP:");

            System.out.println(
                    "Average Time: " + optimizedAverage + " ms"
            );

            System.out.println(
                    "DP Calculations: " + optimizedCalculations
            );

            System.out.println(
                    "Eliminated Candidates: " + eliminatedCandidates
            );

            // Step 10: Display estimated memory
            System.out.println("\nEstimated DP Auxiliary Memory:");

            System.out.println(
                    "Normal DP: " + normalMemory + " bytes"
            );

            System.out.println(
                    "Optimized DP: " + optimizedMemory + " bytes"
            );

            System.out.println(
                    "Normal DP: " + (normalMemory / 1024.0) + " KB"
            );

            System.out.println(
                    "Optimized DP: " + (optimizedMemory / 1024.0) + " KB"
            );
        }
    }

    // Generate synthetic words with different lengths
    public static String generateWord(int index) {

        String alphabet = "abcdefghijklmnopqrstuvwxyz";

        int length = 4 + (index % 10);

        StringBuilder word = new StringBuilder();

        for (int i = 0; i < length; i++) {

            int position = (index + i * 3) % alphabet.length();

            word.append(alphabet.charAt(position));
        }

        return word.toString() + index;
    }
}