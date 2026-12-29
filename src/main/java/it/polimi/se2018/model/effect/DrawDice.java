package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectDiceFromDraftPool;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.dice.Dice;

/**
 * Takes a die from the draft pool.
 */
public class DrawDice extends EffectGame {
    private final Dice chosen;
    private int index;

    /**
     * The player will be asked for the die.
     */
    public DrawDice() {
        super(1);
        chosen = null;
    }

    /**
     * @param chosen die of the draft pool already chosen by the player.
     */
    public DrawDice(Dice chosen) {
        super(0);
        this.chosen = chosen;
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        index = chosen == null ? infoMove[0] : gameBoard.getDicePool().indexOf(chosen);
        gameBoard.addNewDiceToHandFromDicePool(idPlayer, index);
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.putBackDraftedDice(idPlayer, index);
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        return chosen == null ? new SelectDiceFromDraftPool() : null;
    }
}
