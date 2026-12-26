import java.util.Arrays;
import java.util.List;

/**
 * Standalone unit test suite for Milestone 1 (no external test framework required).
 * Run with: java -cp out AutoCorrectTest
 */
public class AutoCorrectTest {

    private static int passed = 0;
    private static int failed = 0;

    public static void main(String[] args) throws Exception {
        System.out.println("Running AutoCorrect Milestone 1 Tests...\n");

        testEditDistanceBasics();
        testEditDistanceEquivalence();
        testNullValidation();
        testGuidelineExample1();
        testGuidelineExample2();
        testGuidelineExerciseReceive();
        testFormValidatorDomain();
        testExactMatchAndDidYouMean();
        testNoMatchAndBlankQuery();
        testCaseInsensitivityAndTrimming();
        testNaiveAndOptimizedParity();
        testDictionaryReaderParsing();

        System.out.println("\n==========================================");
        System.out.printf("Results: %d passed, %d failed%n", passed, failed);
        System.out.println("==========================================");

        if (failed > 0) {
            System.exit(1);
        }
    }

    private static void testEditDistanceBasics() {
        assertEquals(0, EditDistance.calculate("", ""), "empty vs empty");
        assertEquals(5, EditDistance.calculate("hello", ""), "word vs empty");
        assertEquals(5, EditDistance.calculate("", "hello"), "empty vs word");
        assertEquals(0, EditDistance.calculate("mumbai", "mumbai"), "identical words");
        assertEquals(1, EditDistance.calculate("amazom", "amazon"), "single substitution");
        assertEquals(1, EditDistance.calculate("cat", "cart"), "single insertion");
        assertEquals(1, EditDistance.calculate("cart", "cat"), "single deletion");
        assertEquals(3, EditDistance.calculate("kitten", "sitting"), "kitten vs sitting");
    }

    private static void testEditDistanceEquivalence() {
        String[][] pairs = {
            {"", ""},
            {"a", ""},
            {"", "abc"},
            {"cat", "car"},
            {"cat", "dog"},
            {"recieve", "receive"},
            {"bengalor", "bengaluru"},
            {"hyderbad", "hyderabad"},
            {"mit", "massachusetts institute of technology"},
            {"massachusetts institute of technology", "mit"},
            {"iit bomby", "iit bombay"},
            {"short", "muchlongerstring"}
        };

        for (String[] pair : pairs) {
            int normal = EditDistance.calculate(pair[0], pair[1]);
            int optimized = OptimizedEditDistance.calculate(pair[0], pair[1]);
            assertEquals(
                    normal,
                    optimized,
                    "equivalence for \"" + pair[0] + "\" vs \"" + pair[1] + "\"");
        }
    }

    private static void testNullValidation() {
        assertThrows(
                () -> EditDistance.calculate(null, "abc"),
                "EditDistance rejects null first arg");
        assertThrows(
                () -> OptimizedEditDistance.calculate("abc", null),
                "OptimizedEditDistance rejects null second arg");
    }

    private static void testGuidelineExample1() {
        List<WordEntry> dict = Arrays.asList(
                new WordEntry("amazon", 950),
                new WordEntry("amazing", 700),
                new WordEntry("amaze", 300),
                new WordEntry("flipkart", 800));
        SearchEngine engine = new SearchEngine(dict);

        // True Levenshtein: "amazom"->"amazon"=1 (sub m->n), "amazom"->"amaze"=2 (sub o->e, del m).
        // "amazing"=3, "flipkart"=8 (excluded).
        SearchResult res = engine.searchOptimized("amazom", 2, 5);
        assertEquals(2, res.suggestions.size(), "Example 1 count (amazon=1, amaze=2)");
        assertEquals("amazon", res.suggestions.get(0).word, "Example 1 top word");
        assertEquals(1, res.suggestions.get(0).editDistance, "Example 1 amazon distance");
        assertEquals("amaze", res.suggestions.get(1).word, "Example 1 second word");
        assertEquals(2, res.suggestions.get(1).editDistance, "Example 1 amaze distance");
        assertEquals("amazon", res.didYouMean, "Example 1 didYouMean");
        assertTrue(!res.exactMatch, "Example 1 is not exact match");
    }

    private static void testGuidelineExample2() {
        List<WordEntry> dict = Arrays.asList(
                new WordEntry("bat", 100),
                new WordEntry("car", 500),
                new WordEntry("cart", 200),
                new WordEntry("dog", 900));
        SearchEngine engine = new SearchEngine(dict);

        // True Levenshtein: "cat"->"car"=1, "cat"->"cart"=1 (insert r), "cat"->"bat"=1.
        // All three tie at distance 1, so rank by frequency DESC: car (500), cart (200), bat (100).
        // "dog"=3 (excluded).
        SearchResult res = engine.searchOptimized("cat", 2, 5);
        assertEquals(3, res.suggestions.size(), "Example 2 excludes dog");
        assertEquals("car", res.suggestions.get(0).word, "Example 2 #1 car (dist 1, freq 500)");
        assertEquals(1, res.suggestions.get(0).editDistance, "Example 2 car distance");
        assertEquals("cart", res.suggestions.get(1).word, "Example 2 #2 cart (dist 1, freq 200)");
        assertEquals(1, res.suggestions.get(1).editDistance, "Example 2 cart distance");
        assertEquals("bat", res.suggestions.get(2).word, "Example 2 #3 bat (dist 1, freq 100)");
        assertEquals(1, res.suggestions.get(2).editDistance, "Example 2 bat distance");
    }

    private static void testGuidelineExerciseReceive() {
        List<WordEntry> dict = Arrays.asList(
                new WordEntry("receive", 900),
                new WordEntry("relieve", 500),
                new WordEntry("receiver", 400),
                new WordEntry("recipe", 300),
                new WordEntry("review", 200));
        SearchEngine engine = new SearchEngine(dict);

        SearchResult atTwo = engine.searchOptimized("recieve", 2, 5);
        assertEquals(3, atTwo.suggestions.size(), "recieve (T=2) count");
        assertEquals("relieve", atTwo.suggestions.get(0).word, "recieve (T=2) #1 relieve (dist 1)");
        assertEquals("receive", atTwo.suggestions.get(1).word, "recieve (T=2) #2 receive (dist 2, freq 900)");
        assertEquals("recipe", atTwo.suggestions.get(2).word, "recieve (T=2) #3 recipe (dist 2, freq 300)");

        SearchResult atOne = engine.searchOptimized("recieve", 1, 5);
        assertEquals(1, atOne.suggestions.size(), "recieve (T=1) count");
        assertEquals("relieve", atOne.suggestions.get(0).word, "recieve (T=1) #1 relieve");
    }

    private static void testFormValidatorDomain() throws Exception {
        SearchEngine engine = SearchEngine.fromFile(DictionaryReader.DEFAULT_PATH);
        assertTrue(engine.getDictionarySize() >= 200, "real dictionary has >= 200 entries");

        assertEquals("Bengaluru", engine.searchOptimized("bengalor", 2, 5).didYouMean, "bengalor -> Bengaluru");
        assertEquals("Hyderabad", engine.searchOptimized("hyderbad", 2, 5).didYouMean, "hyderbad -> Hyderabad");
        assertEquals("IIT Bombay", engine.searchOptimized("iit bomby", 2, 5).didYouMean, "iit bomby -> IIT Bombay");
        assertEquals("BITS Pilani", engine.searchOptimized("bits pilni", 2, 5).didYouMean, "bits pilni -> BITS Pilani");
        assertEquals(
                "Stanford University",
                engine.searchOptimized("standford university", 2, 5).didYouMean,
                "standford university -> Stanford University");
    }

    private static void testExactMatchAndDidYouMean() throws Exception {
        SearchEngine engine = SearchEngine.fromFile(DictionaryReader.DEFAULT_PATH);
        SearchResult res = engine.searchOptimized("Mumbai", 2, 5);
        assertTrue(res.exactMatch, "Mumbai is exact match");
        assertEquals(null, res.didYouMean, "didYouMean is null for exact match");
        assertEquals(0, res.suggestions.get(0).editDistance, "exact match distance is 0");
    }

    private static void testNoMatchAndBlankQuery() throws Exception {
        SearchEngine engine = SearchEngine.fromFile(DictionaryReader.DEFAULT_PATH);

        SearchResult noMatch = engine.searchOptimized("zzzzqqqqxxxx", 2, 5);
        assertEquals(0, noMatch.suggestions.size(), "no match returns empty suggestions");
        assertEquals(null, noMatch.didYouMean, "no match didYouMean is null");

        SearchResult blank = engine.searchOptimized("   ", 2, 5);
        assertEquals(0, blank.suggestions.size(), "blank query returns empty");
        assertEquals(0L, blank.dpCalculations, "blank query performs 0 DP calculations");
    }

    private static void testCaseInsensitivityAndTrimming() throws Exception {
        SearchEngine engine = SearchEngine.fromFile(DictionaryReader.DEFAULT_PATH);
        SearchResult res = engine.searchOptimized("  HYDERBAD  ", 2, 5);
        assertEquals("Hyderabad", res.didYouMean, "case-insensitive trimmed query matches Hyderabad");
    }

    private static void testNaiveAndOptimizedParity() throws Exception {
        SearchEngine engine = SearchEngine.fromFile(DictionaryReader.DEFAULT_PATH);
        String[] queries = {"bengalor", "pune", "dehli", "iit bomby", "mit", "zzzzqqqq"};

        for (String q : queries) {
            SearchResult naive = engine.searchNaive(q, 2, 5);
            SearchResult opt = engine.searchOptimized(q, 2, 5);

            assertEquals(naive.suggestions.size(), opt.suggestions.size(), "same result count for " + q);
            for (int i = 0; i < naive.suggestions.size(); i++) {
                assertEquals(
                        naive.suggestions.get(i).word,
                        opt.suggestions.get(i).word,
                        "same word at index " + i + " for " + q);
                assertEquals(
                        naive.suggestions.get(i).editDistance,
                        opt.suggestions.get(i).editDistance,
                        "same distance at index " + i + " for " + q);
            }
            assertEquals(0L, naive.eliminatedCandidates, "naive eliminates 0 for " + q);
            assertTrue(
                    opt.eliminatedCandidates > 0,
                    "optimized eliminates > 0 candidates for " + q);
            assertTrue(
                    opt.dpCalculations < naive.dpCalculations,
                    "optimized runs fewer DP calls for " + q);
        }
    }

    private static void testDictionaryReaderParsing() {
        List<String> lines = Arrays.asList(
                "# Comment line",
                "",
                "Bengaluru, 900, city",
                "bengaluru, 950, city",
                "MIT, 800");
        List<WordEntry> parsed = DictionaryReader.parseLines(lines);
        assertEquals(2, parsed.size(), "skips comments/blanks and deduplicates");
        assertEquals(950, parsed.get(0).frequency, "keeps higher frequency duplicate");
        assertEquals("city", parsed.get(0).category, "parses 3-col category");
        assertEquals("general", parsed.get(1).category, "2-col defaults to general");
    }

    private static void assertEquals(Object expected, Object actual, String testName) {
        if ((expected == null && actual == null) || (expected != null && expected.equals(actual))) {
            passed++;
            System.out.println("[PASS] " + testName);
        } else {
            failed++;
            System.out.println("[FAIL] " + testName + " — expected: " + expected + ", actual: " + actual);
        }
    }

    private static void assertTrue(boolean condition, String testName) {
        if (condition) {
            passed++;
            System.out.println("[PASS] " + testName);
        } else {
            failed++;
            System.out.println("[FAIL] " + testName);
        }
    }

    private static void assertThrows(Runnable action, String testName) {
        try {
            action.run();
            failed++;
            System.out.println("[FAIL] " + testName + " — expected exception");
        } catch (IllegalArgumentException e) {
            passed++;
            System.out.println("[PASS] " + testName);
        }
    }
}
