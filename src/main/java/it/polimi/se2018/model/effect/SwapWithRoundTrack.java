package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectDiceFromRoundTrack;
import it.polimi.se2018.model.GameBoard;

/**
 * Swaps the die in hand with one of the round track.
 */
public class SwapWithRoundTrack extends EffectGame {

    public SwapWithRoundTrack() {
        super(2);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        gameBoard.changeDiceBetweenHandAndRoundTrack(idPlayer, infoMove[0], infoMove[1]);
    }

    @Override
    public EventClient eventViewToAsk() {
        return new SelectDiceFromRoundTrack();
    }
}
