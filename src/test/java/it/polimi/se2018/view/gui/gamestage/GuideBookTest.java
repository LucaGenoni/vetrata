package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCards;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.view.UIInterface;
import it.polimi.se2018.view.gui.state.CellState;
import it.polimi.se2018.view.gui.state.Die;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The guide must not teach a wrong rule: every tick, every cross and every point of its films is checked with the model.
 */
class GuideBookTest {

    static Stream<GuideBook.Page> films() {
        return GuideBook.pages().stream().filter(page -> page.scene().containsKey("window"));
    }

    @ParameterizedTest
    @MethodSource("films")
    void theFilmsRespectTheRules(GuideBook.Page page) throws Exception {
        Map<?, ?> scene = page.scene();
        WindowPatternCard window = window(GuideBook.window(scene));
        List<Dice> reserve = GuideBook.list(scene, "reserve").stream().map(die -> dice(GuideBook.die((String) die))).toList();
        Map<Integer, List<?>> placed = new HashMap<>();
        int emptyCells = window.getNumberOfEmptyCell();
        for (Object line : GuideBook.list(scene, "steps")) {
            Map<?, ?> step = (Map<?, ?>) line;
            String what = page.title() + ": " + step.get("say");
            if (step.containsKey("die")) {
                int die = GuideBook.number(step, "die");
                List<?> to = GuideBook.list(step, "to");
                boolean accepted = window.accepts(at(to, 0), at(to, 1), reserve.get(die), true, true, true);
                assertEquals(step.get("ok"), accepted, what);
                if (accepted) {
                    assertNull(placed.put(die, to), what);
                    window.insertDice(at(to, 0), at(to, 1), reserve.get(die));
                }
            } else if (step.containsKey("back")) {
                List<?> from = placed.remove(GuideBook.number(step, "back"));
                window.removeDice(at(from, 0), at(from, 1));
            } else if (step.containsKey("use")) {
                Dice die = reserve.get(GuideBook.number(step, "use"));
                assertEquals(9L, scene.get("card"), "Only this card turns a die");
                die.oppositeValue();
                assertEquals(GuideBook.number(step, "value"), die.getValue(), what);
            } else if (step.containsKey("cells")) {
                List<Integer> cells = GuideBook.list(step, "cells").stream().map(List.class::cast)
                        .map(cell -> at(cell, 0) * 5 + at(cell, 1)).sorted().toList();
                if (step.containsKey("points")) checkPoints(step, window, scene, cells, emptyCells, what);
                else assertEquals(window.positionsWhere((row, column) -> window.accepts(row, column,
                        reserve.get(GuideBook.number(step, "choose")), true, true, true)), cells, what);
            }
        }
    }

    private static void checkPoints(Map<?, ?> step, WindowPatternCard window, Map<?, ?> scene, List<Integer> cells, int emptyCells, String what) {
        int points = ((Long) step.get("points")).intValue();
        if (step.containsKey("goal")) {
            ObjectivePublicCard goal = ObjectivePublicCards.all().get(GuideBook.number(step, "goal"));
            assertEquals(goal.calculatePoint(window), points, what);
            assertEquals(goal.groups(window).stream().flatMap(List::stream).sorted().toList(), cells, what);
        } else if (step.containsKey("secret")) {
            ObjectivePrivateCard secret = new ObjectivePrivateCard(DiceColor.valueOf((String) step.get("secret")));
            assertEquals(secret.calculatePoint(window), points, what);
            assertEquals(secret.positions(window), cells, what);
        } else if (step.get("left").equals("tokens")) {
            assertEquals(GuideBook.number(scene, "tokens"), points, what);
        } else {
            assertEquals(-emptyCells, points, what);
            assertEquals(emptyCells, cells.size(), what);
        }
    }

    /** The dice that are already there at the beginning of a film must be a possible window. */
    @ParameterizedTest
    @MethodSource("films")
    void theWindowsArePossible(GuideBook.Page page) {
        CellState[][] cells = GuideBook.window(page.scene());
        assertEquals(4, cells.length);
        for (int row = 0; row < 4; row++) {
            assertEquals(5, cells[row].length);
            for (int column = 0; column < 5; column++) {
                if (cells[row][column].die() == null) continue;
                CellState[][] others = Arrays.stream(cells).map(CellState[]::clone).toArray(CellState[][]::new);
                others[row][column] = new CellState(null, 0, null);
                WindowPatternCard window = window(others);
                if (window.getNumberOfCellWithDice() > 0) {
                    assertTrue(window.accepts(row, column, dice(cells[row][column].die()), true, true, true), page.title() + " " + row + " " + column);
                }
            }
        }
    }

    @Test
    void theRoundGoesToTheLastPlayerAndBack() {
        Map<?, ?> scene = GuideBook.pages().stream().map(GuideBook.Page::scene).filter(one -> one.containsKey("round")).findFirst().orElseThrow();
        List<Integer> turns = GuideBook.list(scene, "steps").stream().map(step -> GuideBook.number((Map<?, ?>) step, "turn")).toList();
        assertEquals(List.of(0, 1, 2, 3, 4, 5), turns);
        assertEquals(3, GuideBook.list(scene, "round").size());
    }

    @Test
    void theTiesAreTheOnesOfTheRanking() {
        assertEquals(UIInterface.TIE_RULE, GuideBook.ties());
    }

    private static int at(List<?> place, int index) {
        return ((Long) place.get(index)).intValue();
    }

    private static Dice dice(Die die) {
        return new Dice(die.color(), die.value());
    }

    private static WindowPatternCard window(CellState[][] cells) {
        return new WindowPatternCard("", 0, Arrays.stream(cells).map(row -> Arrays.stream(row)
                .map(cell -> new Cell(cell.die() == null ? null : dice(cell.die()), cell.value(), cell.color())).toArray(Cell[]::new)).toArray(Cell[][]::new));
    }
}
