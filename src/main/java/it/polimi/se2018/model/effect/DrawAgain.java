package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.model.GameBoard;

/**
 * Lets the player take a second die in the first turn, the second turn of the round will be skipped.
 */
public class DrawAgain extends EffectGame {

    public DrawAgain() {
        super(0);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        gameBoard.drawAgainAndSkipSecondTurn(idPlayer);
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.undoDrawAgain(idPlayer);
    }
}
