package it.polimi.se2018.model.card.window_pattern_card;

import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.utils.Json;
import it.polimi.se2018.utils.Resources;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Reads the window pattern cards shipped with the game from their JSON files.
 *
 * @author Matteo Formentin
 */
public class WindowPatternCardLoader {
    private static final String FOLDER = "json_window_pattern_card/";
    private static final String[] BASE_CARDS = {
            "alba", "aquilone", "autunno", "bottega", "brina", "campanile", "cometa", "cortile", "falo", "faro",
            "girandola", "laguna", "lanterna", "lucciole", "marea", "mercato", "mosaico", "risaia", "rosone",
            "scogliera", "temporale", "terrazza", "tramonto", "vigneto"};
    /** Only for 5 and 6 players. */
    private static final String[] LARGE_GAME_CARDS = {
            "abbazia", "arcobaleno", "bussola", "chiostro", "fontana", "ghirlanda", "giardino", "libellula",
            "melograno", "nevicata", "pergola", "veliero"};
    private static final int ROWS = 4;
    private static final int COLUMNS = 5;

    /**
     * @return the paths of the files in the resources.
     */
    public static List<String> files() {
        return Stream.of(BASE_CARDS, LARGE_GAME_CARDS).flatMap(names -> paths(names).stream()).toList();
    }

    private static List<String> paths(String[] names) {
        return Arrays.stream(names).map(name -> FOLDER + name + ".json").toList();
    }

    /**
     * @return the cards of the game, new instances at every call.
     * @throws IllegalStateException if a card of the game can't be read, with the name of its file.
     */
    public List<WindowPatternCard> loadCards() {
        return load(BASE_CARDS);
    }

    /**
     * @return the cards added to the ones of {@link #loadCards()} for 5 and 6 players.
     */
    public List<WindowPatternCard> loadLargeGameCards() {
        return load(LARGE_GAME_CARDS);
    }

    private List<WindowPatternCard> load(String[] names) {
        return paths(names).stream().map(file -> readCard(file, Resources.open(file))).toList();
    }

    /**
     * @param stream content of the file, closed at the end.
     */
    WindowPatternCard readCard(String file, InputStream stream) {
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            Map<?, ?> card = (Map<?, ?>) Json.parse(reader);
            String name = Objects.requireNonNull((String) card.get("name"), "name");
            int difficulty = ((Long) card.get("difficult")).intValue();
            return new WindowPatternCard(name, difficulty, readBoard((List<?>) card.get("board")));
        } catch (IOException | RuntimeException ex) {
            throw new IllegalStateException("Carta vetrata non valida: " + file, ex);
        }
    }

    private Cell[][] readBoard(List<?> rows) {
        checkSize(rows, ROWS);
        Cell[][] matrix = new Cell[ROWS][COLUMNS];
        for (int row = 0; row < ROWS; row++) {
            List<?> cells = (List<?>) rows.get(row);
            checkSize(cells, COLUMNS);
            for (int column = 0; column < COLUMNS; column++) matrix[row][column] = readCell((String) cells.get(column));
        }
        return matrix;
    }

    private void checkSize(List<?> array, int expected) {
        if (array.size() != expected) throw new IllegalArgumentException("Servono 4 righe da 5 caselle");
    }

    /**
     * @param restriction "false" for a free cell, a number from 1 to 6 or the name of a color.
     */
    private Cell readCell(String restriction) {
        if (restriction.equals("false")) return new Cell();
        if (restriction.matches("[1-6]")) return new Cell(null, Integer.parseInt(restriction), null);
        return new Cell(null, 0, DiceColor.valueOf(restriction.toUpperCase()));
    }
}
