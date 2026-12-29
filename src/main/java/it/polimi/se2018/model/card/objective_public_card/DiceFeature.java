package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

/**
 * What an objective looks at in a die.
 */
enum DiceFeature {
    COLOR(DiceColor.values().length) {
        @Override
        int of(Dice dice) {
            return dice.getColor().ordinal();
        }
    },
    VALUE(Dice.MAX_VALUE) {
        @Override
        int of(Dice dice) {
            return dice.getValue() - Dice.MIN_VALUE;
        }
    };

    private final int size;

    DiceFeature(int size) {
        this.size = size;
    }

    /**
     * @return the color or the value of the die, as a number from 0 to the number of cases minus one.
     */
    abstract int of(Dice dice);

    /**
     * @return how many dice there are for each color or for each value.
     */
    int[] countEach(Iterable<Dice> diceToCount) {
        int[] counter = new int[size];
        for (Dice dice : diceToCount) counter[of(dice)]++;
        return counter;
    }
}
