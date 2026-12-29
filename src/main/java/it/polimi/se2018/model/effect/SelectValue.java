package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectValueDice;
import it.polimi.se2018.model.GameBoard;

/**
 * Sets the value of the die in hand.
 */
public class SelectValue extends EffectGame {

    public SelectValue() {
        super(1);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        gameBoard.setValueDiceHand(idPlayer, infoMove[0]);
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        return new SelectValueDice();
    }
}
