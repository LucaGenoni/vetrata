package it.polimi.se2018.model.card.window_pattern_card;

import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.utils.Resources;
import org.json.simple.JSONArray;
import org.json.simple.JSONObject;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * Reads the window pattern cards shipped with the game from their JSON files.
 *
 * @author Matteo Formentin
 */
public class WindowPatternCardLoader {
    private static final String FOLDER = "json_window_pattern_card/";
    private static final String[] BASE_CARDS = {
            "aurora_sagradis", "aurorae_magnificus", "Batilo", "belle_sguard", "chromatic_splendor", "comitas",
            "firelight", "firmitas", "fractal_drops", "fulgor_del_cielo", "gravitas", "industria",
            "kaleidoscope_dream", "lux_astram", "lux_mundi", "luz_celestial", "ripples_of_light", "shadow_thief",
            "sun_catcher", "sun_glory", "symphony_of_light", "via_lux", "virtus", "water_of_life"};
    private static final int ROWS = 4;
    private static final int COLUMNS = 5;

    /**
     * @return the paths of the files in the resources.
     */
    public static List<String> files() {
        return Arrays.stream(BASE_CARDS).map(name -> FOLDER + name + ".json").toList();
    }

    /**
     * @return the cards of the game, new instances at every call.
     * @throws IllegalStateException if a card of the game can't be read, with the name of its file.
     */
    public List<WindowPatternCard> loadCards() {
        return files().stream().map(file -> readCard(file, Resources.open(file))).toList();
    }

    /**
     * @param stream content of the file, closed at the end.
     */
    WindowPatternCard readCard(String file, InputStream stream) {
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            JSONObject card = (JSONObject) new JSONParser().parse(reader);
            String name = Objects.requireNonNull((String) card.get("name"), "name");
            int difficulty = ((Long) card.get("difficult")).intValue();
            return new WindowPatternCard(name, difficulty, readBoard((JSONArray) card.get("board")));
        } catch (IOException | ParseException | RuntimeException ex) {
            throw new IllegalStateException("Carta vetrata non valida: " + file, ex);
        }
    }

    private Cell[][] readBoard(JSONArray rows) {
        checkSize(rows, ROWS);
        Cell[][] matrix = new Cell[ROWS][COLUMNS];
        for (int row = 0; row < ROWS; row++) {
            JSONArray cells = (JSONArray) rows.get(row);
            checkSize(cells, COLUMNS);
            for (int column = 0; column < COLUMNS; column++) matrix[row][column] = readCell((String) cells.get(column));
        }
        return matrix;
    }

    private void checkSize(JSONArray array, int expected) {
        if (array.size() != expected) throw new IllegalArgumentException("Servono 4 righe da 5 celle");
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
