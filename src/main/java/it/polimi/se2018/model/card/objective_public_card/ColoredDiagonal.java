package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;

/**
 * One point for every die that touches diagonally another die of the same color.
 *
 * @author Luca Genoni
 */
public class ColoredDiagonal extends ObjectivePublicCard {

    ColoredDiagonal() {
        super(8, "Colori in diagonale", "Per ogni dado che ne tocca in diagonale uno dello stesso colore", 1);
    }

    @Override
    int count(WindowPatternCard window) {
        Cell[][] matrix = window.getMatrix();
        int counter = 0;
        for (int row = 0; row < matrix.length; row++)
            for (int column = 0; column < matrix[row].length; column++)
                if (touchesSameColor(matrix, row, column)) counter++;
        return counter;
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
