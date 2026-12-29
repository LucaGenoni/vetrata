package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;

/**
 * Points for every pair of dice with two given values, anywhere in the window.
 *
 * @author Matteo Formentin
 */
public class NumberPair extends ObjectivePublicCard {
    private final int first;
    private final int second;

    NumberPair(int id, String name, int first, int second) {
        super(id, name, "Set di " + first + " e " + second + " ovunque", 2);
        this.first = first;
        this.second = second;
    }

    @Override
    int count(WindowPatternCard window) {
        int[] values = DiceFeature.VALUE.countEach(window.getDice());
        return Math.min(values[first - Dice.MIN_VALUE], values[second - Dice.MIN_VALUE]);
    }
}
