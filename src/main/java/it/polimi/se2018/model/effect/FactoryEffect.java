package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.model.GameBoard;

/**
 * Puts the die in hand back in the bag and draws another one.
 */
public class FactoryEffect extends EffectGame {

    public FactoryEffect() {
        super(0);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        gameBoard.changeDiceBetweenHandAndFactory(idPlayer);
    }

    @Override
    public boolean isFinal() {
        return true;
    }
}
