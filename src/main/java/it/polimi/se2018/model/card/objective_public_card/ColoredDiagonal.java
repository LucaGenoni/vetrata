package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;

import java.util.List;

/**
 * One point for every die that touches diagonally another die of the same color.
 *
 * @author Luca Genoni
 */
public class ColoredDiagonal extends ObjectivePublicCard {

    ColoredDiagonal() {
        super(8, "Colori in diagonale", "Per ogni dado che ne tocca in diagonale uno dello stesso colore: tre in fila valgono 3", 1);
    }

    @Override
    public List<List<Integer>> groups(WindowPatternCard window) {
        Cell[][] matrix = window.getMatrix();
        return window.positionsWhere((row, column) -> touchesSameColor(matrix, row, column)).stream().map(List::of).toList();
    }

    private boolean touchesSameColor(Cell[][] matrix, int row, int column) {
        Dice dice = matrix[row][column].getDice();
        return dice != null
                && (hasColorOf(dice, matrix, row - 1, column - 1) || hasColorOf(dice, matrix, row - 1, column + 1)
                || hasColorOf(dice, matrix, row + 1, column - 1) || hasColorOf(dice, matrix, row + 1, column + 1));
    }

    private boolean hasColorOf(Dice dice, Cell[][] matrix, int row, int column) {
        if (row < 0 || row >= matrix.length || column < 0 || column >= matrix[row].length) return false;
        Dice other = matrix[row][column].getDice();
        return other != null && other.getColor() == dice.getColor();
    }
}
