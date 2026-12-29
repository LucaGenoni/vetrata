package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectDiceFromRoundTrack;
import it.polimi.se2018.model.GameBoard;

import it.polimi.se2018.model.dice.DiceColor;

/**
 * Chooses the color of a die of the round track, the next effects of the move will use it.
 */
public class ChooseColorOfRoundTrack extends EffectGame {
    private DiceColor color;

    public ChooseColorOfRoundTrack() {
        super(2);
    }

    public DiceColor getColor() {
        return color;
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        color = gameBoard.getDiceOfRoundTrack(infoMove[0], infoMove[1]).getColor();
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        return new SelectDiceFromRoundTrack();
    }
}
