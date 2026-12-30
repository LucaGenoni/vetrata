package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.TurnOptions;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectIncrementOrDecreaseDice;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectCellOfWindow;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.Countdown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageError;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageOk;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectDiceFromDraftPool;
import it.polimi.se2018.model.GameRules;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.Windows;
import it.polimi.se2018.model.card.Deck;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.ToolPrice;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The rules of the solo mode, played as the page would.
 */
class SoloTest {
    private Table table;
    private Player player;

    /**
     * A game with an empty window and the given tool card in the first place.
     */
    private void start(int toolCard) {
        table = Table.alone(1, 7);
        Deck deck = new Deck(new Random(1));
        ToolCard card;
        do card = deck.drawToolCard();
        while (card.getId() != toolCard);
        table.board.getToolCard()[0] = card;
        table.chooseWindow(0, 0);
        player = table.board.getPlayer(0);
        Cell[][] empty = Windows.empty().getMatrix();
        Cell[][] real = table.window(0).getMatrix();
        for (int row = 0; row < empty.length; row++) System.arraycopy(empty[row], 0, real[row], 0, empty[row].length);
    }

    private void setPool(String... dice) {
        table.board.getDicePool().clear();
        for (String die : dice) table.board.getDicePool().add(Windows.dice(die));
    }

    private List<String> pool() {
        return table.board.getDicePool().stream().map(SoloTest::text).toList();
    }

    private static String text(Dice die) {
        return die.getColor().name().substring(0, 1) + die.getValue();
    }

    private boolean available() {
        return table.board.getToolCard()[0].getFavorToken() == 1;
    }

    private String problem() {
        return table.options(0).getCardProblems()[0];
    }

    private void passTheRound() {
        table.endTurn(0);
        table.endTurn(0);
    }

    private void assertNothingSpent() {
        assertTrue(table.board.getSpentDice().isEmpty());
        assertTrue(available());
    }

    @Test
    void theDifficultyIsTheNumberOfToolCards() {
        IntStream.rangeClosed(1, 5).forEach(difficulty -> {
            Table solo = Table.alone(difficulty, 3);
            solo.chooseWindow(0, 2);
            assertEquals(difficulty, solo.board.getToolCard().length);
            assertEquals(2, solo.board.getObjectivePublicCard().length);
            assertEquals(4, solo.board.getDicePool().size());
            assertEquals(0, solo.board.getPlayer(0).getFavorToken());
        });
        assertThrows(IllegalArgumentException.class, () -> GameRules.solo(0));
        assertThrows(IllegalArgumentException.class, () -> GameRules.solo(6));
    }

    @Test
    void theGamesAmongPlayersHaveTheSameRulesAsBefore() {
        for (int players = 2; players <= 4; players++)
            assertEquals(new GameRules(false, 3, 3, 2 * players + 1, 1), GameRules.forPlayers(players));
    }

    @Test
    void aCardForTheDraftedDieCanBeUsedAfterTakingTheDieBack() {
        start(0);
        setPool("B3", "R5", "G2", "Y1");
        table.takeDie(0, 1);
        table.interruptAll(0); // now the choices are the ones of these dice
        table.takeDie(0, 1);
        table.answer(0, 0, 0);
        assertEquals("Si usa prima di piazzare il dado: riprendilo", problem());
        table.interrupt(0);
        assertEquals("", problem());
        table.useTool(0, 0);
        table.answer(0, 0);
        assertEquals(List.of("G2", "Y1"), pool());
        table.assertLast(0, SelectIncrementOrDecreaseDice.class);
    }

    @Test
    void aCardThatHasRolledCanNotBeChosenAgain() {
        start(5);
        setPool("B1", "R5", "G2", "Y3");
        table.useTool(0, 0);
        table.answer(0, 0);
        table.answer(0, 0);
        table.useTool(0, 0);
        table.assertLast(0, SelectCellOfWindow.class);
        assertEquals(TurnOptions.Back.NONE, table.options(0).getBack());
    }

    @Test
    void everyCardAsksForADie() {
        List<ToolPrice> prices = IntStream.range(0, 12).mapToObj(ToolPrice::of).toList();
        assertEquals(6, prices.stream().filter(price -> price.color() == null).map(ToolPrice::value).distinct().count());
        assertEquals(5, prices.stream().map(ToolPrice::color).filter(color -> color != null).distinct().count());
        assertTrue(ToolPrice.of(0).accepts(new Dice(DiceColor.BLUE, 6)));
        assertFalse(ToolPrice.of(0).accepts(new Dice(DiceColor.RED, 6)));
        assertTrue(ToolPrice.of(2).accepts(new Dice(DiceColor.RED, 4)));
        assertFalse(ToolPrice.of(2).accepts(new Dice(DiceColor.RED, 3)));
    }

    @Test
    void thereIsNoTimeLimitAndNoBreak() {
        start(0);
        assertFalse(table.timer.isRunning());
        assertEquals(0, table.count(0, Countdown.class));
        table.changeBreak(0, true);
        table.assertLast(0, MessageError.class);
    }

    @Test
    void theCardIsPaidWithADieThatLeavesTheGame() {
        start(9);
        setPool("P2", "R3", "P5", "G1");
        table.useTool(0, 0);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        SelectDiceFromDraftPool question = (SelectDiceFromDraftPool) table.last(0);
        assertEquals(List.of("P2", "P5"), question.getAllowed().stream().map(SoloTest::text).toList());
        table.answer(0, 1); // a red die does not pay it
        table.assertLast(0, SelectDiceFromDraftPool.class);
        assertEquals(4, pool().size());
        table.answer(0, 2);
        assertEquals(List.of("P2", "R3", "G1"), pool());
        assertFalse(available());
        table.answer(0, 1);
        table.answer(0, 0, 0);
        assertEquals("R4", text(table.window(0).getCell(0, 0).getDice()));
        passTheRound();
        assertEquals("Hai già usato questa carta", problem());
        // the die spent is not on the round track
        assertEquals(List.of("P2", "G1"), table.board.getRoundTrack()[0].stream().map(SoloTest::text).toList());
        assertEquals(1, table.board.getSpentDice().size());
        assertEquals(3, table.board.getTarget());
    }

    @Test
    void goingBackGivesBackTheDieAndTheCard() {
        start(9);
        setPool("P2", "R3", "P5", "G1");
        table.useTool(0, 0);
        table.answer(0, 2);
        table.answer(0, 1);
        table.answer(0, 0, 0);
        table.interruptAll(0);
        assertNothingSpent();
        assertEquals(List.of("P2", "R3", "P5", "G1"), pool());
        assertTrue(player.getHandDice().isEmpty());
        table.useTool(0, 0);
        table.answer(0, 0);
        table.endTurn(0); // the move left halfway goes back too
        assertNothingSpent();
        assertEquals(List.of("P2", "R3", "P5", "G1"), pool());
    }

    @Test
    void theOnlyDieThatPaysGoesBackFromTheHand() {
        start(9);
        setPool("P2", "R3", "B5", "G1");
        table.takeDie(0, 0);
        table.useTool(0, 0);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        assertTrue(player.getHandDice().isEmpty());
        assertEquals(List.of("P2", "R3", "B5", "G1"), pool());
        table.answer(0, 0);
        assertEquals(List.of("R3", "B5", "G1"), pool());
    }

    @Test
    void theDieInHandStaysIfAnotherOnePays() {
        start(9);
        setPool("P2", "R3", "P5", "G1");
        table.takeDie(0, 1);
        table.useTool(0, 0);
        table.answer(0, 0);
        assertEquals("R4", text(player.getHandDice().getFirst()));
        table.interrupt(0); // back to the question of the die that pays
        table.assertLast(0, SelectDiceFromDraftPool.class);
        assertTrue(table.board.getSpentDice().isEmpty());
        assertEquals("R3", text(player.getHandDice().getFirst()));
        table.interruptAll(0);
        assertNothingSpent();
        assertEquals(List.of("P2", "R3", "P5", "G1"), pool());
    }

    @Test
    void aCardThatCannotBePaidSaysWhy() {
        start(9);
        setPool("R2", "R3", "B5", "G1");
        table.endTurn(0);
        assertEquals("Nella riserva manca un dado viola", problem());
        table.useTool(0, 0);
        table.assertLast(0, MessageError.class);
        start(9);
        setPool("P2");
        table.endTurn(0);
        assertEquals("Pagandola non resterebbe un altro dado", problem());
    }

    @Test
    void theRoundTrackCanStayEmpty() {
        start(4);
        setPool("P5", "R3");
        table.placeDie(0);
        table.answer(0, 0);
        table.answer(0, 0, 0);
        table.board.getDicePool().clear();
        passTheRound();
        assertEquals("Il tracciato dei round è vuoto", problem());
    }

    @Test
    void shakingRollsOnlyTheDiceLeftAndCannotBeUndone() {
        start(6);
        setPool("Y2", "R3", "B5", "G1");
        table.endTurn(0);
        table.useTool(0, 0);
        table.answer(0, 0);
        table.assertLast(0, MessageOk.class);
        assertEquals(3, pool().size());
        table.interrupt(0);
        table.assertLast(0, MessageError.class);
        assertFalse(available());
        assertEquals(1, table.board.getSpentDice().size());
    }

    @Test
    void aRerolledDieStaysRerolledAndPaid() {
        start(5);
        setPool("Y1", "R3", "B5", "G1");
        table.useTool(0, 0);
        table.answer(0, 0);
        table.answer(0, 0);
        long errors = table.count(0, MessageError.class);
        table.interrupt(0);
        assertEquals(errors + 1, table.count(0, MessageError.class));
        assertFalse(available());
        table.endTurn(0);
        assertEquals(3, table.board.getDicePool().size() + table.window(0).getDice().size());
    }

    @Test
    void theSecondTurnIsSkippedByWhoDraftsTwice() {
        start(7);
        setPool("R6", "R3", "B5", "G1");
        table.takeDie(0, 1);
        table.answer(0, 0, 0);
        table.useTool(0, 0);
        table.answer(0, 0);
        table.answer(0, 0);
        table.answer(0, 0, 1);
        table.endTurn(0);
        assertEquals(1, table.board.getCurrentRound());
        assertEquals(1, table.board.getRoundTrack()[0].size());
    }

    @Test
    void eachEmptyCellCostsThreePoints() {
        start(0);
        setPool("R6", "R3", "B5", "G1");
        table.takeDie(0, 0);
        table.answer(0, 0, 0);
        for (int i = 0; i < 20 && !table.board.isOver(); i++) table.endTurn(0);
        assertTrue(table.board.isOver());
        int privatePoints = player.getPrivateObject().calculatePoint(table.window(0));
        int publicPoints = Arrays.stream(table.board.getObjectivePublicCard())
                .mapToInt(card -> card.calculatePoint(table.window(0))).sum();
        assertEquals(privatePoints + publicPoints - 3 * 19, total());
        assertFalse(table.board.isSoloWon());
    }

    private int total() {
        var podium = table.received.get(0).stream()
                .filter(it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdateStatPodium.class::isInstance)
                .map(it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdateStatPodium.class::cast)
                .findFirst().orElseThrow();
        int[] row = podium.getSortedPlayer()[0];
        return row[row.length - 1];
    }

    @Test
    void onlyMorePointsThanTheTargetWin() {
        for (int over = -1; over <= 1; over++) {
            table = Table.alone(1, 7);
            table.chooseWindow(0, 0);
            for (int i = 0; i < 19; i++) table.endTurn(0);
            // a full window, and a track as high as its points minus the difference
            Cell[][] full = Windows.full().getMatrix();
            Cell[][] real = table.window(0).getMatrix();
            for (int row = 0; row < full.length; row++) System.arraycopy(full[row], 0, real[row], 0, full[row].length);
            var window = table.window(0);
            int points = table.board.getPlayer(0).getPrivateObject().calculatePoint(window)
                    + Arrays.stream(table.board.getObjectivePublicCard()).mapToInt(card -> card.calculatePoint(window)).sum();
            int target = points - over;
            for (var round : table.board.getRoundTrack()) if (round != null) round.clear();
            for (int left = target; left > 0; left -= 6) table.board.getRoundTrack()[0].add(new Dice(DiceColor.RED, Math.min(6, left)));
            table.board.getDicePool().clear();
            table.endTurn(0);
            assertEquals(target, table.board.getTarget());
            assertEquals(points, total());
            assertEquals(over > 0, table.board.isSoloWon(), "points " + points + ", target " + target);
        }
    }
}
