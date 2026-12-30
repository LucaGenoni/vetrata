package it.polimi.se2018.model.card;

import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.io.Serializable;

/**
 * In the solo mode a tool card is paid with a die of the draft pool: of a color, or of a value.
 *
 * @param color null if the die is chosen by its value.
 * @param value 0 if the die is chosen by its color.
 */
public record ToolPrice(DiceColor color, int value) implements Serializable {

    /**
     * @param id of the tool card.
     */
    public static ToolPrice of(int id) {
        return switch (id) {
            case 0 -> byColor(DiceColor.BLUE);
            case 1 -> byColor(DiceColor.RED);
            case 2 -> byValue(4);
            case 3 -> byValue(2);
            case 4 -> byValue(5);
            case 5 -> byValue(1);
            case 6 -> byColor(DiceColor.YELLOW);
            case 7 -> byValue(6);
            case 8 -> byColor(DiceColor.GREEN);
            case 9 -> byColor(DiceColor.PURPLE);
            case 10 -> byValue(3);
            case 11 -> byColor(DiceColor.RED);
            default -> throw new IllegalArgumentException("Unknown tool card " + id);
        };
    }

    private static ToolPrice byColor(DiceColor color) {
        return new ToolPrice(color, 0);
    }

    private static ToolPrice byValue(int value) {
        return new ToolPrice(null, value);
    }

    public boolean accepts(Dice die) {
        return color == null ? die.getValue() == value : die.getColor() == color;
    }

    /**
     * @return the die asked, for the texts of the game.
     */
    public String die() {
        if (color == null) return "un dado di valore " + value;
        return "un dado " + switch (color) {
            case RED -> "rosso";
            case YELLOW -> "giallo";
            case GREEN -> "verde";
            case BLUE -> "blu";
            case PURPLE -> "viola";
        };
    }
}
