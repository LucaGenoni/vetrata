package it.polimi.se2018.controller;

import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.dice.Dice;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;

/**
 * Counts the points in another way than the game, directly from the text of the rules.
 */
final class PointCounter {
    private static final int[] POINTS = {6, 5, 5, 4, 2, 2, 2, 5, 1, 4};
    /** The secret objectives of 5 and 6 players, from the one with id 5: a cell is row * 5 + column. */
    private static final int[][] SECRET_CELLS = {
            {0, 4, 15, 19}, {5, 9, 10, 14}, {2, 7, 12, 17}, {6, 8, 11, 13}, {3, 7, 11, 15}, {1, 7, 13, 19}};

    private PointCounter() {
    }

    static int total(Player player, int[] publicCards) {
        Dice[][] dice = new Dice[4][5];
        List<Dice> all = new ArrayList<>();
        Cell[][] matrix = player.getPlayerWindowPattern().getMatrix();
        for (int i = 0; i < 20; i++) {
            Dice die = matrix[i / 5][i % 5].getDice();
            dice[i / 5][i % 5] = die;
            if (die != null) all.add(die);
        }
        int total = player.getFavorToken() - (20 - all.size());
        int secret = player.getPrivateObject().getId();
        if (secret < 5) for (Dice die : all) total += die.getColor().ordinal() == secret ? die.getValue() : 0;
        else for (int cell : SECRET_CELLS[secret - 5]) total += dice[cell / 5][cell % 5] == null ? 0 : dice[cell / 5][cell % 5].getValue();
        for (int id : publicCards) total += POINTS[id] * times(id, dice, all);
        return total;
    }

    private static int times(int id, Dice[][] dice, List<Dice> all) {
        Function<Dice, Object> feature = id == 0 || id == 1 || id == 9 ? Dice::getColor : Dice::getValue;
        return switch (id) {
            case 0, 2 -> lines(dice, 4, 5, false, feature);
            case 1, 3 -> lines(dice, 5, 4, true, feature);
            case 4, 5, 6 -> Math.min(withValue(all, 2 * id - 7), withValue(all, 2 * id - 6));
            case 7 -> IntStream.rangeClosed(1, 6).map(value -> withValue(all, value)).min().orElseThrow();
            case 8 -> diagonals(dice);
            default -> IntStream.range(0, 5).map(color ->
                    (int) all.stream().filter(die -> die.getColor().ordinal() == color).count()).min().orElseThrow();
        };
    }

    private static int lines(Dice[][] dice, int lines, int length, boolean columns, Function<Dice, Object> feature) {
        int count = 0;
        for (int line = 0; line < lines; line++) {
            HashSet<Object> different = new HashSet<>();
            for (int i = 0; i < length; i++) {
                Dice die = columns ? dice[i][line] : dice[line][i];
                if (die != null) different.add(feature.apply(die));
            }
            if (different.size() == length) count++;
        }
        return count;
    }

    private static int withValue(List<Dice> all, int value) {
        return (int) all.stream().filter(die -> die.getValue() == value).count();
    }

    private static int diagonals(Dice[][] dice) {
        HashSet<Integer> cells = new HashSet<>();
        for (int a = 0; a < 20; a++)
            for (int b = 0; b < 20; b++) {
                boolean diagonal = Math.abs(a / 5 - b / 5) == 1 && Math.abs(a % 5 - b % 5) == 1;
                Dice one = dice[a / 5][a % 5];
                Dice other = dice[b / 5][b % 5];
                if (diagonal && one != null && other != null && one.getColor() == other.getColor()) cells.add(a);
            }
        return cells.size();
    }
}
