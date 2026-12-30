package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectCellOfWindow;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The secret objectives of the cells must be worth about as much as the ones of the colors: measured on games of 6
 * players, both of players that put any die anywhere and of players that play for their objective.
 */
class PrivateObjectivesTest {
    private static final int GAMES = Integer.getInteger("balance", 20);
    private static final int PLAYERS = 6;
    private static final List<ObjectivePrivateCard> CARDS = Stream.concat(
            Arrays.stream(DiceColor.values()).map(ObjectivePrivateCard::new),
            Arrays.stream(ObjectivePrivateCard.Cells.values()).map(ObjectivePrivateCard::new)).toList();

    @Test
    void anyDieAnywhere() {
        double[] mean = new double[CARDS.size()];
        int windows = 0;
        for (int seed = 0; seed < GAMES; seed++) {
            for (WindowPatternCard window : play(seed, null)) {
                for (int i = 0; i < CARDS.size(); i++) mean[i] += CARDS.get(i).calculatePoint(window);
                windows++;
            }
        }
        for (int i = 0; i < CARDS.size(); i++) mean[i] /= windows;
        assertBalanced("any die anywhere", mean, 0.2);
    }

    @Test
    void playingForTheObjective() {
        double[] mean = new double[CARDS.size()];
        for (int i = 0; i < CARDS.size(); i++) {
            int windows = 0;
            for (int seed = 0; seed < GAMES / 5; seed++) {
                for (WindowPatternCard window : play(seed, CARDS.get(i))) {
                    mean[i] += CARDS.get(i).calculatePoint(window);
                    windows++;
                }
            }
            mean[i] /= windows;
        }
        assertBalanced("playing for it", mean, 0.3);
    }

    private static void assertBalanced(String how, double[] mean, double tolerance) {
        double colors = Arrays.stream(mean, 0, DiceColor.values().length).average().orElseThrow();
        for (int i = 0; i < CARDS.size(); i++) {
            System.out.printf("BALANCE %s: %s %.2f%n", how, CARDS.get(i).getName(), mean[i]);
            assertTrue(Math.abs(mean[i] - colors) <= colors * tolerance, how + ", " + CARDS.get(i).getName() + ": " + mean[i]);
        }
    }

    /**
     * @param wanted the objective that everybody plays for, null to play at random.
     * @return the windows at the end of a game without tool cards.
     */
    private static List<WindowPatternCard> play(long seed, ObjectivePrivateCard wanted) {
        Table table = new Table(PLAYERS, seed);
        Random random = new Random(seed);
        for (int i = 0; i < PLAYERS; i++) table.chooseWindow(i, random.nextInt(4));
        while (table.endings == 0) {
            int player = table.current();
            placeBest(table, player, random, wanted);
            table.endTurn(player);
        }
        return Arrays.stream(table.board.getPlayer()).map(it.polimi.se2018.model.Player::getPlayerWindowPattern).toList();
    }

    private static void placeBest(Table table, int player, Random random, ObjectivePrivateCard wanted) {
        double best = Double.NEGATIVE_INFINITY;
        int[] move = null;
        List<Dice> pool = new ArrayList<>(table.board.getDicePool());
        for (int die = 0; die < pool.size(); die++) {
            table.takeDie(player, die);
            if (!(table.last(player) instanceof SelectCellOfWindow cells)) continue;
            for (int cell = 0; cell < 20; cell++) {
                if (!cells.getCells()[cell / 5][cell % 5]) continue;
                double value = random.nextDouble() + (wanted == null ? 0 : worth(wanted, pool.get(die), cell));
                if (value > best) {
                    best = value;
                    move = new int[]{die, cell};
                }
            }
            table.interrupt(player);
        }
        if (move == null) return;
        table.takeDie(player, move[0]);
        table.answer(player, move[1] / 5, move[1] % 5);
    }

    /**
     * High dice where they count, low ones where they do not.
     */
    private static int worth(ObjectivePrivateCard wanted, Dice die, int cell) {
        if (wanted.getDiceColor() != null) return die.getColor() == wanted.getDiceColor() ? 10 * die.getValue() : 0;
        boolean counts = ObjectivePrivateCard.Cells.values()[wanted.getId() - DiceColor.values().length].positions().contains(cell);
        return counts ? 10 * die.getValue() : -die.getValue();
    }
}
