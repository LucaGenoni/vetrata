package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Points for every full row, or column, whose dice are all different in color or in value.
 *
 * @author Matteo Formentin
 */
public class DifferentLine extends ObjectivePublicCard {
    private final DiceFeature feature;
    private final boolean byRow;

    DifferentLine(int id, String name, String description, int point, DiceFeature feature, boolean byRow) {
        super(id, name, description, point);
        this.feature = feature;
        this.byRow = byRow;
    }

    @Override
    int count(WindowPatternCard window) {
        Cell[][] matrix = window.getMatrix();
        int lines = byRow ? matrix.length : matrix[0].length;
        int length = byRow ? matrix[0].length : matrix.length;
        int counter = 0;
        for (int line = 0; line < lines; line++) {
            List<Dice> dice = new ArrayList<>();
            for (int i = 0; i < length; i++) {
                Cell cell = byRow ? matrix[line][i] : matrix[i][line];
                if (cell.getDice() != null) dice.add(cell.getDice());
            }
            if (dice.size() == length && allDifferent(dice)) counter++;
        }
        return counter;
    }

    private boolean allDifferent(List<Dice> dice) {
        return Arrays.stream(feature.countEach(dice)).allMatch(times -> times <= 1);
    }
}
