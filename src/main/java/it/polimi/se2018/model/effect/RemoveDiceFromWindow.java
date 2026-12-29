package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectCellOfWindow;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;

import it.polimi.se2018.model.dice.DiceColor;

import java.util.function.Supplier;

/**
 * Takes in hand a die already placed in the window, to move it.
 */
public class RemoveDiceFromWindow extends EffectGame {
    private final Supplier<DiceColor> allowedColor;
    private final InsertDice previousMove;
    private int line;
    private int column;

    /**
     * Any die can be moved.
     */
    public RemoveDiceFromWindow() {
        this(() -> null, null);
    }

    /**
     * @param allowedColor gives the only color that can be moved, null for any, when the effect is applied.
     * @param previousMove where the same card has just placed another die, which can't be moved again, or null.
     */
    public RemoveDiceFromWindow(Supplier<DiceColor> allowedColor, InsertDice previousMove) {
        super(2);
        this.allowedColor = allowedColor;
        this.previousMove = previousMove;
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        if (previousMove != null && previousMove.isAt(infoMove[0], infoMove[1])) throw new GameException("Scegli un dado diverso dal primo");
        line = infoMove[0];
        column = infoMove[1];
        gameBoard.moveDiceFromWindowPatternToHand(idPlayer, line, column, allowedColor.get());
    }

    boolean isAt(int line, int column) {
        return this.line == line && this.column == column;
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        gameBoard.putBackDiceInWindow(idPlayer, line, column);
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        WindowPatternCard window = gameBoard.getPlayer(idPlayer).getPlayerWindowPattern();
        DiceColor color = allowedColor.get();
        return new SelectCellOfWindow(window.cellsWhere((row, col) -> {
            Dice dice = window.getCell(row, col).getDice();
            return dice != null && (color == null || color == dice.getColor())
                    && (previousMove == null || !previousMove.isAt(row, col));
        }), new int[0][][]);
    }
}
