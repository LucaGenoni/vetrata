package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectDiceFromRoundTrack;
import it.polimi.se2018.model.GameBoard;

/**
 * Swaps the die in hand with one of the round track.
 */
public class SwapWithRoundTrack extends EffectGame {
    private int round;
    private int index;

    public SwapWithRoundTrack() {
        super(2);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        round = infoMove[0];
        index = infoMove[1];
        gameBoard.changeDiceBetweenHandAndRoundTrack(idPlayer, round, index);
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.changeDiceBetweenHandAndRoundTrack(idPlayer, round, index);
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        return new SelectDiceFromRoundTrack();
    }
}
