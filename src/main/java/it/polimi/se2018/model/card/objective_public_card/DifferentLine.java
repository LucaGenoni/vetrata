package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;

import java.util.ArrayList;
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
    public List<List<Integer>> groups(WindowPatternCard window) {
        Cell[][] matrix = window.getMatrix();
        int lines = byRow ? matrix.length : matrix[0].length;
        int length = byRow ? matrix[0].length : matrix.length;
        List<List<Integer>> groups = new ArrayList<>();
        for (int line = 0; line < lines; line++) {
            int current = line;
            List<Integer> full = window.positionsWhere((row, column) ->
                    (byRow ? row : column) == current && matrix[row][column].getDice() != null);
            if (full.size() == length && allDifferent(full, window)) groups.add(full);
        }
        return groups;
    }

    private boolean allDifferent(List<Integer> positions, WindowPatternCard window) {
        return positions.stream().map(position -> feature.of(window.getDice(position))).distinct().count() == positions.size();
    }
}
