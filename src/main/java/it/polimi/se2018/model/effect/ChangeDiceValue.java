package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.model.GameBoard;

/**
 * Changes the die in hand without asking anything: rolls it again or turns it upside down.
 */
public class ChangeDiceValue extends EffectGame {
    private final boolean roll;

    /**
     * @param roll true to roll the die, false to turn it to the opposite face.
     */
    public ChangeDiceValue(boolean roll) {
        super(0);
        this.roll = roll;
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        if (roll) gameBoard.rollDiceInHand(idPlayer);
        else gameBoard.oppositeFaceDice(idPlayer);
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.oppositeFaceDice(idPlayer);
    }

    @Override
    public boolean isFinal() {
        return roll;
    }
}
