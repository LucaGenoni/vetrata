package it.polimi.se2018.model.dice;

/**
 * Where the dice of a game come from.
 *
 * @author Luca Genoni
 */
public interface FactoryDice {

    /**
     * @return a new die, already rolled, or null if there are no more dice.
     */
    Dice createDice();

    /**
     * Puts a die back, it can be drawn again.
     */
    void removeDice(Dice dice);
}
