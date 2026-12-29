package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectCellOfWindow;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.dice.Dice;

import java.util.Arrays;
import java.util.stream.IntStream;

/**
 * Places the die in hand in the window. The die is either the one drafted in this turn or one moved from another cell.
 */
public class InsertDice extends EffectGame {
    private final boolean adjacentRestriction;
    private final boolean colorRestriction;
    private final boolean valueRestriction;
    private final RemoveDiceFromWindow removal;
    private int line;
    private int column;

    /**
     * Places the die drafted in this turn.
     *
     * @param adjacentRestriction true if the die must touch another one, false if it must not.
     * @param colorRestriction    true to check the color required by the cell.
     * @param valueRestriction    true to check the value required by the cell.
     */
    public InsertDice(boolean adjacentRestriction, boolean colorRestriction, boolean valueRestriction) {
        this(adjacentRestriction, colorRestriction, valueRestriction, null);
    }

    /**
     * Moves a die of the window.
     *
     * @param removal the effect that took the die, which can't go back to the same cell.
     */
    public InsertDice(boolean adjacentRestriction, boolean colorRestriction, boolean valueRestriction,
                      RemoveDiceFromWindow removal) {
        super(2);
        this.adjacentRestriction = adjacentRestriction;
        this.colorRestriction = colorRestriction;
        this.valueRestriction = valueRestriction;
        this.removal = removal;
    }

    @Override
    void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        if (removal != null && removal.isAt(infoMove[0], infoMove[1])) throw new GameException("Sposta il dado in un'altra casella");
        line = infoMove[0];
        column = infoMove[1];
        gameBoard.insertDice(idPlayer, line, column, adjacentRestriction, colorRestriction, valueRestriction, removal == null);
    }

    boolean isAt(int line, int column) {
        return this.line == line && this.column == column;
    }

    @Override
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
        if (removal == null) gameBoard.takeBackPlacedDice(idPlayer, line, column);
        else gameBoard.moveDiceFromWindowPatternToHand(idPlayer, line, column, null);
    }

    @Override
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        Player player = gameBoard.getPlayer(idPlayer);
        boolean[][] cells = player.getPlayerWindowPattern().cellsWhere(
                (row, col) -> allows(player, player.getHandDice().getFirst(), row, col));
        return new SelectCellOfWindow(cells, gameBoard.gainsOfDiceInHand(idPlayer, cells));
    }

    /**
     * @return true if there is a cell for the die.
     */
    public boolean fits(Player player, Dice dice) {
        return Arrays.stream(player.getPlayerWindowPattern().cellsWhere((row, col) -> allows(player, dice, row, col)))
                .anyMatch(cells -> IntStream.range(0, cells.length).anyMatch(i -> cells[i]));
    }

    private boolean allows(Player player, Dice dice, int row, int col) {
        return (removal == null || !removal.isAt(row, col)) && player.getPlayerWindowPattern()
                .accepts(row, col, dice, adjacentRestriction, colorRestriction, valueRestriction);
    }
}
