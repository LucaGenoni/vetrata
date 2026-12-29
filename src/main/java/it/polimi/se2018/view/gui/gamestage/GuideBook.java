package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.utils.Resources;
import it.polimi.se2018.view.gui.state.CellState;
import it.polimi.se2018.view.gui.state.Die;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * The texts and the films of the guide, in a file shared with the web page.
 */
final class GuideBook {

    private static final String FILE = "web/guide.json";
    private static final Map<?, ?> CONTENT = load();

    private GuideBook() {
    }

    /**
     * @param scene what the film of the page does.
     */
    record Page(String title, String text, Map<?, ?> scene) {
    }

    static List<Page> pages() {
        return list(CONTENT, "pages").stream().map(page -> (Map<?, ?>) page)
                .map(page -> new Page((String) page.get("title"), (String) page.get("text"), (Map<?, ?>) page.get("scene")))
                .toList();
    }

    static String ties() {
        return (String) CONTENT.get("ties");
    }

    /**
     * @return the path of a small drawing, 40 units wide.
     */
    static String drawing(String name) {
        return (String) list((Map<?, ?>) CONTENT.get("drawings"), name).getLast();
    }

    static List<?> list(Map<?, ?> from, String name) {
        return from.get(name) instanceof List<?> found ? found : List.of();
    }

    /**
     * @return the number, or -1 if there is none.
     */
    static int number(Map<?, ?> from, String name) {
        return from.get(name) instanceof Long found ? found.intValue() : -1;
    }

    /**
     * @param text a letter for the color and the value, like B5.
     */
    static Die die(String text) {
        return new Die(text.charAt(1) - '0', color(text.charAt(0)));
    }

    /**
     * @return the cells of the window of a film, by row and then by column.
     */
    static CellState[][] window(Map<?, ?> scene) {
        return list(scene, "window").stream()
                .map(row -> Stream.of(((String) row).split(" ")).map(GuideBook::cell).toArray(CellState[]::new))
                .toArray(CellState[][]::new);
    }

    /**
     * @param text a dot for an empty cell, B5 for a die, b for a cell that wants a color, 5 for one that wants a value.
     */
    private static CellState cell(String text) {
        if (text.length() == 2) return new CellState(die(text), 0, null);
        char kind = text.charAt(0);
        if (Character.isDigit(kind)) return new CellState(null, kind - '0', null);
        return new CellState(null, 0, kind == '.' ? null : color(Character.toUpperCase(kind)));
    }

    private static DiceColor color(char letter) {
        return Arrays.stream(DiceColor.values()).filter(color -> color.name().charAt(0) == letter).findFirst().orElseThrow();
    }

    private static Map<?, ?> load() {
        try (Reader reader = new InputStreamReader(Resources.open(FILE), StandardCharsets.UTF_8)) {
            return (Map<?, ?>) new JSONParser().parse(reader);
        } catch (IOException | ParseException ex) {
            throw new IllegalStateException("Guide not readable", ex);
        }
    }
}
