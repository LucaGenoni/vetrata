package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.ValueDiceWrongException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectIncrementOrDecreaseDice;
import it.polimi.se2018.model.GameBoard;

/**
 * Adds or subtracts 1 to the die in hand.
 */
public class IncreaseOrDecrease extends EffectGame {
    private boolean increase;

    public IncreaseOrDecrease() {
        super(1);
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        if (Math.abs(infoMove[0]) != 1) throw new ValueDiceWrongException();
        increase = infoMove[0] == 1;
        gameBoard.increaseOrDecrease(idPlayer, increase);
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.increaseOrDecrease(idPlayer, !increase);
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        return new SelectIncrementOrDecreaseDice();
    }
}
