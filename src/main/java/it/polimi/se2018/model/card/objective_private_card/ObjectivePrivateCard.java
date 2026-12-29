package it.polimi.se2018.model.card.objective_private_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.io.Serializable;
import java.util.List;

/**
 * The secret objective of a player: one point for every value on the dice of its color.
 *
 * @author Matteo Formentin
 */
public class ObjectivePrivateCard implements Serializable {
    private final DiceColor diceColor;

    public ObjectivePrivateCard(DiceColor diceColor) {
        this.diceColor = diceColor;
    }

    public int getId() {
        return diceColor.ordinal();
    }

    public DiceColor getDiceColor() {
        return diceColor;
    }

    public String getName() {
        return "Dadi " + adjective();
    }

    public String getDescription() {
        return "Sommi i valori dei tuoi dadi " + adjective() + "\nUn 5, per esempio, vale 5 punti";
    }

    private String adjective() {
        return switch (diceColor) {
            case RED -> "rossi";
            case YELLOW -> "gialli";
            case GREEN -> "verdi";
            case BLUE -> "blu";
            case PURPLE -> "viola";
        };
    }

    public int calculatePoint(WindowPatternCard window) {
        return positions(window).stream().mapToInt(position -> window.getDice(position).getValue()).sum();
    }

    /**
     * @return where the dice of its color are, see {@link WindowPatternCard#positionsWhere}.
     */
    public List<Integer> positions(WindowPatternCard window) {
        return window.positionsWhere((row, column) -> {
            Dice dice = window.getCell(row, column).getDice();
            return dice != null && dice.getColor() == diceColor;
        });
    }
}
