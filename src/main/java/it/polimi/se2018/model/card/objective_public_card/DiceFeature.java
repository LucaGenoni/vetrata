package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.util.List;
import java.util.stream.IntStream;

/**
 * What an objective looks at in a die.
 */
enum DiceFeature {
    COLOR(DiceColor.values().length) {
        @Override
        int of(Dice dice) {
            return dice.getColor().ordinal();
        }
    },
    VALUE(Dice.MAX_VALUE) {
        @Override
        int of(Dice dice) {
            return dice.getValue() - Dice.MIN_VALUE;
        }
    };

    private final int size;

    DiceFeature(int size) {
        this.size = size;
    }

    /**
     * @return the color or the value of the die, as a number from 0 to the number of cases minus one.
     */
    abstract int of(Dice dice);

    /**
     * @return where the dice of each color or of each value are.
     */
    List<List<Integer>> positionsOfEach(WindowPatternCard window) {
        Cell[][] matrix = window.getMatrix();
        return IntStream.range(0, size).mapToObj(feature -> window.positionsWhere((row, column) ->
                matrix[row][column].getDice() != null && of(matrix[row][column].getDice()) == feature)).toList();
    }

    /**
     * @return as many groups as possible, with one die of each kind.
     */
    static List<List<Integer>> oneOfEach(List<List<Integer>> kinds) {
        int groups = kinds.stream().mapToInt(List::size).min().orElse(0);
        return IntStream.range(0, groups).mapToObj(group -> kinds.stream().map(kind -> kind.get(group)).toList()).toList();
    }
}
