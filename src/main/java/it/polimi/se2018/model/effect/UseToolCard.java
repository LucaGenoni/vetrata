package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.model.GameBoard;

/**
 * Pays a tool card, before its effects.
 */
public class UseToolCard extends EffectGame {
    private final int card;
    private int cost;

    /**
     * @param card position of the card on the table.
     */
    public UseToolCard(int card) {
        super(0);
        this.card = card;
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        cost = gameBoard.useToolCard(idPlayer, card);
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.giveBackToolCard(idPlayer, card, cost);
    }
}
