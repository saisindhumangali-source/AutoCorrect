public class Main {

    public static void main(String[] args) {

        String word1 = "kitten";
        String word2 = "sitting";

        int normal = EditDistance.calculate(word1, word2);

        int optimized = OptimizedEditDistance.calculate(word1, word2);

        System.out.println("Normal DP Distance: " + normal);

        System.out.println("Optimized DP Distance: " + optimized);
    }
}