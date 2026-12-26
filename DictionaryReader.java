import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Loads approved form-validator vocabulary entries from a CSV file.
 * Supports both "word,frequency" and "word,frequency,category" lines.
 * Skips blank lines and comment lines starting with '#'.
 */
public class DictionaryReader {

    public static final String DEFAULT_PATH = "dictionary.txt";

    public static List<WordEntry> loadWords() throws IOException {
        return loadWords(Path.of(DEFAULT_PATH));
    }

    public static List<WordEntry> loadWords(String filePath) throws IOException {
        return loadWords(Path.of(filePath));
    }

    public static List<WordEntry> loadWords(Path path) throws IOException {
        List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
        return parseLines(lines);
    }

    public static List<WordEntry> parseLines(List<String> lines) {
        Map<String, WordEntry> uniqueByNormalized = new LinkedHashMap<>();

        for (int lineNumber = 0; lineNumber < lines.size(); lineNumber++) {
            String raw = lines.get(lineNumber).trim();
            if (raw.isEmpty() || raw.startsWith("#")) {
                continue;
            }

            String[] parts = raw.split(",", -1);
            if (parts.length < 2 || parts.length > 3) {
                throw new IllegalArgumentException(
                        "Invalid dictionary entry at line " + (lineNumber + 1) + ": " + raw);
            }

            String word = parts[0].trim();
            if (word.isEmpty()) {
                throw new IllegalArgumentException(
                        "Empty word at line " + (lineNumber + 1) + ": " + raw);
            }

            int frequency;
            try {
                frequency = Integer.parseInt(parts[1].trim());
            } catch (NumberFormatException e) {
                throw new IllegalArgumentException(
                        "Invalid frequency at line " + (lineNumber + 1) + ": " + raw, e);
            }

            String category = (parts.length == 3) ? parts[2].trim() : "general";
            WordEntry entry = new WordEntry(word, frequency, category);
            String key = word.toLowerCase(Locale.ROOT);

            WordEntry existing = uniqueByNormalized.get(key);
            if (existing == null || entry.frequency > existing.frequency) {
                uniqueByNormalized.put(key, entry);
            }
        }

        return new ArrayList<>(uniqueByNormalized.values());
    }
}
