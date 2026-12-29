package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.model.GameBoard;

/**
 * Rolls again all the dice of the draft pool.
 */
public class RollDicePool extends EffectGame {

    public RollDicePool() {
        super(0);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        gameBoard.rollDicePool(idPlayer);
    }

    @Override
    public boolean isFinal() {
        return true;
    }
}
