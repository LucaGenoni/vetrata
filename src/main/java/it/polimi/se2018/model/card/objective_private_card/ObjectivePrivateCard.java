package it.polimi.se2018.model.card.objective_private_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.io.Serializable;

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
        return switch (diceColor) {
            case RED -> "Sfumature Rosse";
            case YELLOW -> "Sfumature Gialle";
            case GREEN -> "Sfumature Verdi";
            case BLUE -> "Sfumature Blu";
            case PURPLE -> "Sfumature Viola";
        };
    }

    public String getDescription() {
        return "Somma dei valori su tutti i dadi " + switch (diceColor) {
            case RED -> "rossi";
            case YELLOW -> "gialli";
            case GREEN -> "verdi";
            case BLUE -> "blu";
            case PURPLE -> "viola";
        };
    }

    public int calculatePoint(WindowPatternCard window) {
        return window.getDice().stream()
                .filter(dice -> dice.getColor() == diceColor)
                .mapToInt(Dice::getValue)
                .sum();
    }
}
