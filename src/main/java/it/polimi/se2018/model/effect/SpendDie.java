package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectDiceFromDraftPool;
import it.polimi.se2018.model.GameBoard;

/**
 * Pays a tool card in the solo mode: the die chosen leaves the game.
 */
public class SpendDie extends EffectGame {
    private final int card;
    private int index;

    /**
     * @param card position of the card on the table.
     */
    public SpendDie(int card) {
        super(1);
        this.card = card;
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        gameBoard.spendDie(idPlayer, card, infoMove[0]);
        index = infoMove[0];
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.giveBackSpentDie(idPlayer, index);
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        return new SelectDiceFromDraftPool(gameBoard.diceThatPay(card));
    }
}
