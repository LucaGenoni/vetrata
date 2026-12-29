package it.polimi.se2018.view.gui;

import it.polimi.se2018.utils.Resources;
import javafx.scene.paint.Color;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The colors that come out by chance, so a look at the screens is not enough: all the dice, all the secret objectives.
 */
class ColorsTest {

    private static final String PROGRAM = "gui/style.css";
    private static final String PAGE = "web/style.css";
    private static final Color DARK = Color.web("#14181c");

    @Test
    void everyDieCanBeRead() throws IOException {
        Map<String, String> program = find(PROGRAM, "\\.die\\.(\\w+\\.v\\d) \\{ -face: (#\\w+; )-(mark: #\\w+)");
        assertEquals(30, program.size());
        program.forEach((die, colors) -> {
            String[] both = colors.split("; mark: ");
            assertReadable(die, Color.web(both[0]), Color.web(both[1]));
        });
        assertEquals(program, find(PAGE, "\\.(\\w+\\.v\\d) \\{ --face: (#\\w+; )--(mark: #\\w+)"));
    }

    @Test
    void everySecretObjectiveCanBeRead() throws IOException {
        Map<String, String> program = find(PROGRAM, "-dice-(\\w+): (#)(\\w+)");
        assertEquals(5, program.size());
        program.forEach((color, value) -> assertReadable(color, Color.web(value), color.equals("yellow") ? DARK : Color.WHITE));
        assertEquals(program, find(PAGE, "--(red|yellow|green|blue|purple): (#)(\\w+)"));
    }

    private static void assertReadable(String name, Color back, Color text) {
        double contrast = Contrast.of(back, text);
        assertTrue(contrast >= Contrast.NORMAL, name + ": " + contrast);
    }

    private static Map<String, String> find(String file, String pattern) throws IOException {
        try (InputStream stream = Resources.open(file)) {
            Map<String, String> found = new TreeMap<>();
            Matcher matcher = Pattern.compile(pattern).matcher(new String(stream.readAllBytes(), StandardCharsets.UTF_8));
            while (matcher.find()) found.put(matcher.group(1), matcher.group(2) + matcher.group(3));
            return found;
        }
    }
}
