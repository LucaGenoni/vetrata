package it.polimi.se2018.model.card.window_pattern_card;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The window pattern cards that the user adds in the folder {@value #FOLDER}, next to where the server is started.
 * A wrong file is skipped.
 *
 * @author Matteo Formentin
 */
public class CustomWindows {
    static final String FOLDER = "custom_window_pattern_card";
    private static final Logger LOGGER = Logger.getLogger(CustomWindows.class.getName());

    private final WindowPatternCardLoader loader = new WindowPatternCardLoader();

    public List<WindowPatternCard> loadCards() {
        return loadCards(Path.of(FOLDER));
    }

    List<WindowPatternCard> loadCards(Path folder) {
        List<WindowPatternCard> cards = new ArrayList<>();
        if (!Files.isDirectory(folder)) return cards;
        try (DirectoryStream<Path> files = Files.newDirectoryStream(folder, "*.json")) {
            for (Path file : files) addCard(cards, file);
        } catch (IOException ex) {
            LOGGER.log(Level.WARNING, ex, () -> "Folder of the custom cards not readable: " + folder);
        }
        return cards;
    }

    private void addCard(List<WindowPatternCard> cards, Path file) throws IOException {
        try {
            cards.add(loader.readCard(file.toString(), Files.newInputStream(file)));
        } catch (IllegalStateException ex) {
            LOGGER.log(Level.WARNING, "{0}: {1}", new Object[]{ex.getMessage(), ex.getCause()});
        }
    }
}
