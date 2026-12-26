import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.ArrayList;
import java.io.IOException;

public class DictionaryReader {

    public static List<WordEntry> loadWords() throws IOException {

        List<String> lines = Files.readAllLines(Path.of("dictionary.txt"));

        List<WordEntry> words = new ArrayList<>();

        for (String line : lines) {

            String[] parts = line.split(",");

            String word = parts[0];

            int frequency = Integer.parseInt(parts[1]);

            WordEntry entry = new WordEntry(word, frequency);

            words.add(entry);
        }

        return words;
    }
}