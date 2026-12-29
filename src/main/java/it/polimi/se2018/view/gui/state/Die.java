package it.polimi.se2018.view.gui.state;

import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.util.List;

/**
 * A die as the player sees it. Immutable, so it never changes under the scene that shows it.
 */
public record Die(int value, DiceColor color) {

    static Die of(Dice dice) {
        return dice == null ? null : new Die(dice.getValue(), dice.getColor());
    }

    static List<Die> listOf(List<Dice> dice) {
        return dice == null ? List.of() : dice.stream().map(Die::of).toList();
    }
}
