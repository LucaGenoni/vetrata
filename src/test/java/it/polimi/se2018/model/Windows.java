package it.polimi.se2018.model;

import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.util.Arrays;

/**
 * Builds windows for the tests from text: a cell is ".." when empty or a color letter and a value, like "R5".
 */
public final class Windows {

    private Windows() {
    }

    public static WindowPatternCard of(String... rows) {
        Cell[][] matrix = Arrays.stream(rows)
                .map(row -> Arrays.stream(row.split(" ")).map(Windows::cell).toArray(Cell[]::new))
                .toArray(Cell[][]::new);
        return new WindowPatternCard("test", 3, matrix);
    }

    public static WindowPatternCard empty() {
        return of(".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
    }

    /**
     * The full window used by the tests of the points since 2018.
     */
    public static WindowPatternCard full() {
        return of("Y5 G4 B2 P3 R2", "P1 Y6 R5 G2 Y3", "Y3 B1 G6 R4 P2", "B1 G2 P4 G5 R4");
    }

    private static Cell cell(String text) {
        return text.equals("..") ? new Cell() : new Cell(dice(text), 0, null);
    }

    public static Dice dice(String text) {
        DiceColor color = Arrays.stream(DiceColor.values())
                .filter(c -> c.name().charAt(0) == text.charAt(0)).findFirst().orElseThrow();
        return new Dice(color, text.charAt(1) - '0');
    }
}
