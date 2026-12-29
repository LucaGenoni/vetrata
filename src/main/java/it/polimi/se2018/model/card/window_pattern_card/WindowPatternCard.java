package it.polimi.se2018.model.card.window_pattern_card;

import it.polimi.se2018.exception.gameboard_exception.cell_exception.RestrictionCellOccupiedException;
import it.polimi.se2018.exception.gameboard_exception.window_exception.*;
import it.polimi.se2018.model.dice.Dice;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.IntStream;

/**
 * The window of a player, it checks the placement rules.
 *
 * @author Luca Genoni
 */
public class WindowPatternCard implements Serializable {
    private final String name;
    private final int difficulty;
    private final Cell[][] matrix;

    public WindowPatternCard(String name, int difficulty, Cell[][] matrix) {
        this.name = name;
        this.difficulty = difficulty;
        this.matrix = matrix;
    }

    public WindowPatternCard copy() {
        Cell[][] cells = new Cell[matrix.length][];
        for (int row = 0; row < matrix.length; row++) {
            cells[row] = new Cell[matrix[row].length];
            for (int column = 0; column < matrix[row].length; column++) cells[row][column] = matrix[row][column].copy();
        }
        return new WindowPatternCard(name, difficulty, cells);
    }

    public String getName() {
        return name;
    }

    public int getDifficulty() {
        return difficulty;
    }

    public Cell[][] getMatrix() {
        return matrix;
    }

    public Cell getCell(int line, int column) {
        return matrix[line][column];
    }

    /**
     * @return the dice placed in the window.
     */
    public List<Dice> getDice() {
        List<Dice> dice = new ArrayList<>();
        for (Cell[] row : matrix)
            for (Cell cell : row) if (cell.getDice() != null) dice.add(cell.getDice());
        return dice;
    }

    /**
     * @param position see {@link #positionsWhere}.
     */
    public Dice getDice(int position) {
        return matrix[position / matrix[0].length][position % matrix[0].length].getDice();
    }

    /**
     * @return the positions of the cells that respect the condition, counted by row from the first one.
     */
    public List<Integer> positionsWhere(CellCondition condition) {
        int columns = matrix[0].length;
        return IntStream.range(0, matrix.length * columns)
                .filter(position -> condition.test(position / columns, position % columns)).boxed().toList();
    }

    public int getNumberOfCellWithDice() {
        return getDice().size();
    }

    public int getNumberOfEmptyCell() {
        return matrix.length * matrix[0].length - getNumberOfCellWithDice();
    }

    /**
     * Inserts a die checking all the restrictions.
     */
    public void insertDice(int line, int column, Dice dice) throws WindowRestriction {
        insertDice(line, column, dice, true, true, true);
    }

    /**
     * Inserts a die. Some tool cards ignore one restriction, but two dice with the same color or value can never touch
     * orthogonally.
     *
     * @param adjacentRestriction true if the die must touch another one, false if it must not. The first one is always
     *                            on the edge.
     * @param colorRestriction    true to check the color required by the cell.
     * @param valueRestriction    true to check the value required by the cell.
     * @throws WindowRestriction if the die can't be placed there, the window doesn't change.
     */
    public void insertDice(int line, int column, Dice dice, boolean adjacentRestriction,
                           boolean colorRestriction, boolean valueRestriction) throws WindowRestriction {
        checkIndex(line, column);
        if (matrix[line][column].getDice() != null) throw new RestrictionCellOccupiedException();
        checkPosition(line, column, adjacentRestriction);
        if (hasOrthogonalDice(line, column, near -> near.getColor() == dice.getColor()))
            throw new RestrictionColorViolatedException();
        if (hasOrthogonalDice(line, column, near -> near.getValue() == dice.getValue()))
            throw new RestrictionValueViolatedException();
        matrix[line][column].insertDice(dice, colorRestriction, valueRestriction);
    }

    /**
     * @return true if {@link #insertDice(int, int, Dice, boolean, boolean, boolean)} would place the die.
     */
    public boolean accepts(int line, int column, Dice dice, boolean adjacentRestriction, boolean colorRestriction,
                           boolean valueRestriction) {
        try {
            copy().insertDice(line, column, dice, adjacentRestriction, colorRestriction, valueRestriction);
            return true;
        } catch (WindowRestriction _) {
            return false;
        }
    }

    /**
     * A condition on the position of a cell.
     */
    public interface CellCondition {
        boolean test(int line, int column);
    }

    /**
     * @return for each cell, if it respects the condition.
     */
    public boolean[][] cellsWhere(CellCondition condition) {
        boolean[][] cells = new boolean[matrix.length][];
        for (int line = 0; line < matrix.length; line++) {
            cells[line] = new boolean[matrix[line].length];
            for (int column = 0; column < matrix[line].length; column++) cells[line][column] = condition.test(line, column);
        }
        return cells;
    }

    /**
     * Puts back a die removed from this cell, without checks on the restrictions.
     */
    public void putBackDice(int line, int column, Dice dice) throws WindowRestriction {
        matrix[line][column].insertDice(dice, false, false);
    }

    public Dice removeDice(int line, int column) throws WindowRestriction {
        checkIndex(line, column);
        return matrix[line][column].removeDice();
    }

    private void checkIndex(int line, int column) throws WindowRestriction {
        if (line < 0 || line >= matrix.length) throw new IndexRowOutOfWindowException();
        if (column < 0 || column >= matrix[line].length) throw new IndexColumnOutOfWindowException();
    }

    private void checkPosition(int line, int column, boolean mustTouch) throws WindowRestriction {
        if (getNumberOfCellWithDice() == 0) {
            if (!isOnEdge(line, column)) throw new RestrictionAdjacentFirstDiceViolatedException();
        } else if (mustTouch != touchesDice(line, column)) {
            if (mustTouch) throw new RestrictionAdjacentViolatedException();
            throw new RestrictionAntiAdjacentViolatedException();
        }
    }

    private boolean isOnEdge(int line, int column) {
        return line == 0 || line == matrix.length - 1 || column == 0 || column == matrix[line].length - 1;
    }

    private boolean touchesDice(int line, int column) {
        for (int i = -1; i <= 1; i++)
            for (int j = -1; j <= 1; j++)
                if ((i != 0 || j != 0) && matches(line + i, column + j, dice -> true)) return true;
        return false;
    }

    private boolean hasOrthogonalDice(int line, int column, Predicate<Dice> condition) {
        return matches(line - 1, column, condition) || matches(line + 1, column, condition)
                || matches(line, column - 1, condition) || matches(line, column + 1, condition);
    }

    /**
     * @return true if the cell exists and its die respects the condition.
     */
    private boolean matches(int line, int column, Predicate<Dice> condition) {
        if (line < 0 || line >= matrix.length || column < 0 || column >= matrix[line].length) return false;
        Dice dice = matrix[line][column].getDice();
        return dice != null && condition.test(dice);
    }
}
