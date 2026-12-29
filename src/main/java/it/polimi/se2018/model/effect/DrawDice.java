package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectDiceFromDraftPool;
import it.polimi.se2018.model.GameBoard;

/**
 * Takes a die from the draft pool.
 */
public class DrawDice extends EffectGame {

    public DrawDice() {
        super(1);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        gameBoard.addNewDiceToHandFromDicePool(idPlayer, infoMove[0]);
    }

    @Override
    public EventClient eventViewToAsk() {
        return new SelectDiceFromDraftPool();
    }
}
