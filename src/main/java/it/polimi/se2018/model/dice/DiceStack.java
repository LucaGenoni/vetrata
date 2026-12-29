package it.polimi.se2018.model.dice;

import it.polimi.se2018.exception.gameboard_exception.NoDiceException;

import java.util.LinkedList;
import java.util.Random;

/**
 * An ordered group of dice: the draft pool, the hand of a player or a round of the round track.
 *
 * @author Luca Genoni
 */
public class DiceStack extends LinkedList<Dice> {

    /**
     * @throws NoDiceException if there is no die in that position.
     */
    public Dice getDice(int index) throws NoDiceException {
        if (index < 0 || index >= size()) throw new NoDiceException();
        return get(index);
    }

    public void reRollAllDiceInStack(Random random) {
        for (Dice dice : this) dice.rollDice(random);
    }

    public DiceStack copy() {
        DiceStack copy = new DiceStack();
        for (Dice dice : this) copy.add(dice.copy());
        return copy;
    }
}
