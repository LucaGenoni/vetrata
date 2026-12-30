package it.polimi.se2018.model;

import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCards;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.DiceColor;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ScoreTest {
    private static final List<ObjectivePublicCard> CARDS = ObjectivePublicCards.all();

    private static void assertPublicPoints(WindowPatternCard window, Integer... expected) {
        assertEquals(List.of(expected), CARDS.stream().map(card -> card.calculatePoint(window)).toList());
    }

    @Test
    void pointsOfAFullWindow() {
        // color row, color column, value row, value column, 1-2, 3-4, 5-6, values, diagonals, colors
        assertPublicPoints(Windows.full(), 12, 5, 10, 12, 6, 6, 4, 10, 12, 12);
    }

    @Test
    void emptyWindowHasNoPoints() {
        assertPublicPoints(Windows.empty(), 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Test
    void anEmptyCellSpoilsOnlyItsOwnLine() {
        WindowPatternCard window = Windows.of(".. R1 G2 B3 P4", "Y1 G2 B3 P4 R5", "R2 B3 P4 Y5 G6", "Y3 P4 R5 G6 B1");
        assertPublicPoints(window, 18, 20, 15, 16, 6, 8, 4, 10, 11, 12);
    }

    @Test
    void diagonalsDoNotRememberTheWindowOfAnotherPlayer() {
        ObjectivePublicCard diagonals = CARDS.get(8);
        assertEquals(12, diagonals.calculatePoint(Windows.full()));
        assertEquals(0, diagonals.calculatePoint(Windows.empty()));
    }

    /**
     * The diagonals count the dice, not the pairs, and a die in the middle only once.
     */
    @Test
    void threeDiceOnADiagonalGiveThreePoints() {
        WindowPatternCard window = Windows.of("R1 .. .. .. ..", ".. R2 .. .. ..", ".. .. R3 .. ..", ".. .. .. .. ..");
        assertEquals(3, CARDS.get(8).calculatePoint(window));
        assertEquals(List.of(List.of(0), List.of(6), List.of(12)), CARDS.get(8).groups(window));
    }

    @Test
    void noDieIsInTwoGroups() {
        for (ObjectivePublicCard card : CARDS) {
            List<Integer> dice = card.groups(Windows.full()).stream().flatMap(List::stream).toList();
            assertEquals(dice.size(), dice.stream().distinct().count(), card.getName());
        }
    }

    @Test
    void privateObjectiveAddsTheValuesOfItsColor() {
        List<Integer> points = Stream.of(DiceColor.values())
                .map(color -> new ObjectivePrivateCard(color).calculatePoint(Windows.full())).toList();
        assertEquals(List.of(15, 17, 19, 4, 10), points);
    }

    @Test
    void privateObjectiveOfCellsAddsTheValuesInItsCells() {
        List<Integer> points = Stream.of(ObjectivePrivateCard.Cells.values())
                .map(cells -> new ObjectivePrivateCard(cells).calculatePoint(Windows.full())).toList();
        assertEquals(List.of(12, 9, 17, 13, 10, 17), points);
        WindowPatternCard window = Windows.of("R5 .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. G3");
        ObjectivePrivateCard corners = new ObjectivePrivateCard(ObjectivePrivateCard.Cells.CORNERS);
        assertEquals(8, corners.calculatePoint(window));
        assertEquals(List.of(0, 19), corners.positions(window));
    }

    @Test
    void totalIncludesThePublicObjectives() {
        assertEquals(10 + 6 + 5 + 2 - 4, new Score(0, 10, new int[]{6, 5, 0}, 2, 4).total());
    }

    @Test
    void rankingBreaksTheTies() {
        Score loser = new Score(3, 1, new int[]{0}, 0, 0);
        Score total = new Score(0, 1, new int[]{29}, 0, 0);
        Score privatePoints = new Score(1, 9, new int[]{11}, 0, 0);
        Score tokens = new Score(2, 8, new int[]{10}, 2, 0);
        Score lessTokens = new Score(0, 8, new int[]{11}, 1, 0);
        assertEquals(List.of(total, privatePoints, tokens, lessTokens, loser),
                Stream.of(loser, lessTokens, tokens, privatePoints, total).sorted(Score.ranking(1, 4)).toList());
    }

    @Test
    void lastTieIsWonByWhoPlayedLater() {
        // player 1 starts the last round, so the order is 1, 2, 0
        List<Score> sorted = Stream.of(0, 1, 2).map(i -> new Score(i, 5, new int[]{5}, 1, 0))
                .sorted(Score.ranking(1, 3)).toList();
        assertEquals(List.of(0, 2, 1), sorted.stream().map(Score::player).toList());
    }
}
