package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageError;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageOk;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.TurnOptions;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.ControllerEnough;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.Windows;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.ObjectOutputStream;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Every tool card, played as a client would.
 */
class ToolCardTest {
    private Table table;
    private Player player;

    /**
     * Player 0 starts the game, has the given window and a tool card.
     */
    private void start(int toolCard, String... window) {
        table = Table.playing(2, toolCard);
        player = table.board.getPlayer(0);
        Cell[][] given = (window.length == 0 ? Windows.empty() : Windows.of(window)).getMatrix();
        Cell[][] real = table.window(0).getMatrix();
        for (int row = 0; row < given.length; row++) System.arraycopy(given[row], 0, real[row], 0, given[row].length);
    }

    private void setPool(String... dice) {
        table.board.getDicePool().clear();
        for (String die : dice) table.board.getDicePool().add(Windows.dice(die));
    }

    private void finishRound() {
        int round = table.board.getCurrentRound();
        while (table.board.getCurrentRound() == round) table.endTurn(table.current());
    }

    private void goToTurnOfPlayer0() {
        while (table.current() != 0) table.endTurn(table.current());
    }

    private String cell(int row, int column) {
        Dice dice = table.window(0).getCell(row, column).getDice();
        return dice == null ? ".." : text(dice);
    }

    private static String text(Dice dice) {
        return dice.getColor().name().substring(0, 1) + dice.getValue();
    }

    private void assertRefused() {
        assertInstanceOf(MessageError.class, table.last(0));
    }

    @Test
    void changesTheValueByOne() {
        start(0);
        setPool("R6");
        table.useTool(0, 0);
        table.answer(0, 0);
        table.assertLast(0, SelectIncrementOrDecreaseDice.class);
        table.answer(0, 1);
        table.assertLast(0, SelectIncrementOrDecreaseDice.class);
        table.answer(0, 5);
        table.assertLast(0, SelectIncrementOrDecreaseDice.class);
        table.answer(0, -1);
        table.answer(0, 0, 0);
        assertEquals("R5", cell(0, 0));
        table.assertLast(0, MessageOk.class);
    }

    @Test
    void movesADieIgnoringTheColorOfTheCell() {
        moveOnRestrictedCell(1, new Cell(null, 0, DiceColor.GREEN), true);
        moveOnRestrictedCell(1, new Cell(null, 6, null), false);
    }

    @Test
    void movesADieIgnoringTheValueOfTheCell() {
        moveOnRestrictedCell(2, new Cell(null, 6, null), true);
        moveOnRestrictedCell(2, new Cell(null, 0, DiceColor.GREEN), false);
    }

    private void moveOnRestrictedCell(int card, Cell target, boolean allowed) {
        start(card, "R1 .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
        table.window(0).getMatrix()[3][4] = target;
        table.useTool(0, 0);
        table.answer(0, 2, 2);
        assertEquals("R1", cell(0, 0));
        table.answer(0, 0, 0);
        table.answer(0, 3, 4);
        assertEquals(allowed ? "R1" : "..", cell(3, 4));
        if (allowed) return;
        table.interrupt(0);
        assertEquals("R1", cell(0, 0));
    }

    @Test
    void movesExactlyTwoDice() {
        start(3, "R1 G2 .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
        table.useTool(0, 0);
        table.answer(0, 0, 0);
        table.answer(0, 1, 0);
        table.answer(0, 0, 1);
        table.answer(0, 2, 1);
        assertEquals(List.of("..", "..", "R1", "G2"), List.of(cell(0, 0), cell(0, 1), cell(1, 0), cell(2, 1)));
        table.assertLast(0, MessageOk.class);
    }

    @Test
    void theTwoDiceToMoveAreDifferent() {
        start(3, "R1 G2 .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
        table.useTool(0, 0);
        table.answer(0, 0, 0);
        table.answer(0, 0, 0);
        assertEquals(1, player.getHandDice().size());
        table.answer(0, 1, 0);
        table.answer(0, 1, 0);
        assertEquals("R1", cell(1, 0));
        table.assertLast(0, SelectCellOfWindow.class);
        assertTrue(player.getHandDice().isEmpty());
    }

    @Test
    void withOnlyOneDieMovedTheWindowGoesBackAsBefore() {
        for (boolean diceInHand : new boolean[]{true, false}) {
            start(3, "R1 G2 .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
            table.useTool(0, 0);
            table.answer(0, 0, 0);
            table.answer(0, 1, 0);
            if (diceInHand) table.answer(0, 0, 1);
            table.endTurn(0);
            assertEquals(List.of("R1", "G2", ".."), List.of(cell(0, 0), cell(0, 1), cell(1, 0)));
            assertEquals(5, table.board.getDicePool().size());
        }
    }

    @Test
    void swapsADieWithTheRoundTrack() {
        start(4);
        table.useTool(0, 0);
        assertRefused();
        finishRound();
        goToTurnOfPlayer0();
        setPool("R6");
        table.board.getRoundTrack()[0].clear();
        table.board.getRoundTrack()[0].add(Windows.dice("B2"));
        table.board.getRoundTrack()[0].add(Windows.dice("Y3"));
        table.useTool(0, 0);
        table.answer(0, 0);
        table.assertLast(0, SelectDiceFromRoundTrack.class);
        table.answer(0, 1, 0);
        table.answer(0, 0, 2);
        table.answer(0, 0, 1);
        assertEquals("Y3", text(player.getHandDice().getFirst()));
        assertEquals(List.of("B2", "R6"), table.board.getRoundTrack()[0].stream().map(ToolCardTest::text).toList());
    }

    @Test
    void rollsTheDraftedDie() {
        start(5);
        table.placeDie(0);
        table.answer(0, 0);
        Dice drafted = player.getHandDice().getFirst();
        table.useTool(0, 0);
        table.assertLast(0, SelectCellOfWindow.class);
        assertSame(drafted, player.getHandDice().getFirst());
        table.endTurn(0);
        assertTrue(table.board.getDicePool().contains(drafted));
    }

    @Test
    void rollsTheDraftPoolOnlyInTheSecondTurnBeforeDrafting() {
        start(6);
        table.useTool(0, 0);
        assertRefused();
        assertEquals(1, table.board.getToolCard()[0].getFavorToken());
        while (player.isFirstTurn()) table.endTurn(table.current());
        goToTurnOfPlayer0();
        table.takeDie(0, 0);
        table.useTool(0, 0);
        table.assertLast(0, MessageOk.class);
        assertTrue(player.getHandDice().isEmpty(), "The die was not placed yet, so it is rolled with the others");

        start(6);
        table.endTurn(0);
        table.endTurn(1);
        table.endTurn(1);
        table.takeDie(0, 0);
        ControllerTest.placeSomewhere(table, 0);
        table.useTool(0, 0);
        assertRefused();

        start(6);
        table.endTurn(0);
        table.endTurn(1);
        table.endTurn(1);
        table.useTool(0, 0);
        table.assertLast(0, MessageOk.class);
        assertEquals(5, table.board.getDicePool().size());
    }

    @Test
    void draftsTwiceAndSkipsTheSecondTurn() {
        start(7);
        setPool("R1", "G2", "B3", "Y4", "P5");
        table.useTool(0, 0);
        assertRefused();
        table.placeDie(0);
        table.answer(0, 0);
        table.useTool(0, 0);
        assertRefused();
        table.takeDie(0, 0);
        table.answer(0, 0, 0);
        table.useTool(0, 0);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        table.interrupt(0);
        assertEquals("R1", cell(0, 0));
        assertTrue(player.isHasPlaceANewDice());
        table.useTool(0, 0);
        table.answer(0, 0);
        table.answer(0, 0, 1);
        assertEquals(List.of("R1", "G2"), List.of(cell(0, 0), cell(0, 1)));
        table.endTurn(0);
        table.endTurn(1);
        assertEquals(1, table.current());
        table.endTurn(1);
        assertEquals(1, table.board.getCurrentRound());
        // the next round has both turns again
        assertEquals(1, table.current());
        table.endTurn(1);
        table.endTurn(0);
        assertEquals(0, table.current());
    }

    @Test
    void placesADieAwayFromTheOthers() {
        start(8, "R1 .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
        setPool("G2");
        table.useTool(0, 0);
        table.answer(0, 0);
        table.answer(0, 0, 1);
        table.assertLast(0, SelectCellOfWindow.class);
        table.answer(0, 2, 2);
        assertEquals("G2", cell(2, 2));
    }

    @Test
    void theFirstDieIsAlwaysOnTheEdge() {
        start(8);
        table.useTool(0, 0);
        table.answer(0, 0);
        table.answer(0, 2, 2);
        assertEquals("..", cell(2, 2));
        table.answer(0, 3, 2);
        assertNotEquals("..", cell(3, 2));
    }

    @Test
    void turnsTheDieUpsideDown() {
        start(9);
        setPool("G2");
        table.useTool(0, 0);
        table.answer(0, 0);
        table.answer(0, 0, 0);
        assertEquals("G5", cell(0, 0));
    }

    @Test
    void takesANewDieFromTheBagAndChoosesItsValue() {
        start(10);
        table.useTool(0, 0);
        table.answer(0, 0);
        table.assertLast(0, SelectValueDice.class);
        table.answer(0, 7);
        table.assertLast(0, SelectValueDice.class);
        table.answer(0, 4);
        table.answer(0, 0, 0);
        assertEquals("4", cell(0, 0).substring(1));
        assertEquals(4, table.board.getDicePool().size());
    }

    private void startColorCutter() {
        start(11, "R1 G2 .. .. ..", ".. R3 .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
        table.useTool(0, 0);
        assertRefused();
        finishRound();
        goToTurnOfPlayer0();
        table.board.getRoundTrack()[0].clear();
        table.board.getRoundTrack()[0].add(Windows.dice("R6"));
        table.useTool(0, 0);
        table.answer(0, 0, 0);
        table.answer(0, 0, 1);
        assertEquals("G2", cell(0, 1));
        table.answer(0, 0, 0);
        table.answer(0, 0, 2);
        assertEquals("R1", cell(0, 2));
        table.assertLast(0, SelectCellOfWindow.class);
    }

    @Test
    void movesTwoDiceOfTheColorChosenOnTheRoundTrack() {
        startColorCutter();
        table.answer(0, 1, 1);
        table.answer(0, 1, 0);
        assertEquals(List.of("..", "G2", "R1", "R3"), List.of(cell(0, 0), cell(0, 1), cell(0, 2), cell(1, 0)));
    }

    @Test
    void canStopAfterTheFirstOfTheTwoDiceOfTheColor() {
        startColorCutter();
        table.answer(0, 1, 1);
        table.placeDie(0);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        assertEquals(List.of("..", "R1", "R3"), List.of(cell(0, 0), cell(0, 2), cell(1, 1)));
    }

    @Test
    void secondUseCostsTwoTokens() {
        start(9);
        int tokens = player.getFavorToken();
        table.useTool(0, 0);
        assertEquals(tokens - 1, player.getFavorToken());
        table.answer(0, 0);
        ControllerTest.placeSomewhere(table, 0);
        table.useTool(0, 0);
        assertRefused();
        table.endTurn(0);
        int others = table.board.getPlayer(1).getFavorToken();
        table.useTool(1, 0);
        assertEquals(others - 2, table.board.getPlayer(1).getFavorToken());
    }

    /**
     * The player has the die, the tokens and the card as before.
     */
    private void assertGoesBack(int card, Runnable move) {
        start(card, "R1 G2 .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
        finishRound();
        goToTurnOfPlayer0();
        setPool("R3", "B4", "G5");
        table.board.getRoundTrack()[0].clear();
        table.board.getRoundTrack()[0].add(Windows.dice("G6"));
        int tokens = player.getFavorToken();
        table.useTool(0, 0);
        move.run();
        assertNotEquals(TurnOptions.Back.NONE, table.options(0).getBack());
        table.interruptAll(0);
        table.assertLast(0, MessageOk.class);
        assertEquals(tokens, player.getFavorToken());
        assertEquals(1, table.board.getToolCard()[0].getFavorToken());
        assertFalse(player.isHasUsedToolCard());
        assertTrue(player.getHandDice().isEmpty());
        assertEquals(List.of("R3", "B4", "G5"), table.board.getDicePool().stream().map(ToolCardTest::text).toList());
        assertEquals("G6", text(table.board.getRoundTrack()[0].getFirst()));
        assertEquals(List.of("R1", "G2"), List.of(cell(0, 0), cell(0, 1)));
        assertEquals("", table.options(0).getCardProblems()[0]);
    }

    @Test
    void aCardLeftHalfwayGoesBack() {
        assertGoesBack(0, () -> {
        });
        assertGoesBack(0, () -> {
            table.answer(0, 1);
            table.answer(0, 1);
        });
        assertGoesBack(3, () -> {
            table.answer(0, 0, 0);
            table.answer(0, 1, 0);
            table.answer(0, 0, 1);
        });
        assertGoesBack(4, () -> {
            table.answer(0, 2);
            table.answer(0, 0, 0);
        });
        assertGoesBack(9, () -> table.answer(0, 1));
        assertGoesBack(11, () -> {
            table.answer(0, 0, 0);
            table.answer(0, 0, 1);
        });
    }

    @Test
    void aDieAlreadyRolledStaysInHand() {
        start(5);
        int tokens = player.getFavorToken();
        table.useTool(0, 0);
        table.answer(0, 0);
        assertEquals(TurnOptions.Back.NONE, table.options(0).getBack());
        table.interrupt(0);
        assertEquals(1, player.getHandDice().size());
        assertEquals(tokens - 1, player.getFavorToken());
        assertTrue(player.isHasUsedToolCard());
    }

    @Test
    void theOptionalPartOfACardCanBeLeft() {
        startColorCutter();
        assertTrue(table.options(0).isEnough());
        assertEquals(0, table.options(0).getCardInUse());
        table.send(0, new ControllerEnough());
        table.assertLast(0, MessageOk.class);
        assertTrue(player.isHasUsedToolCard());
        assertEquals("R1", cell(0, 2));
        table.interrupt(0);
        assertEquals("..", cell(0, 2));
        table.answer(0, 0, 0);
        assertInstanceOf(MessageError.class, table.received.getFirst().stream()
                .filter(MessageError.class::isInstance).reduce((_, next) -> next).orElseThrow());
        table.interruptAll(0);
        assertFalse(player.isHasUsedToolCard());
        assertEquals("R1", cell(0, 0));
    }

    @Test
    void theDraftedDieGoesBackWithTheCardThatUsesIt() {
        start(0);
        setPool("R3", "B4");
        table.takeDie(0, 1);
        table.useTool(0, 0);
        table.assertLast(0, SelectIncrementOrDecreaseDice.class);
        table.answer(0, 1);
        table.interrupt(0);
        table.assertLast(0, SelectIncrementOrDecreaseDice.class);
        assertEquals("B4", text(player.getHandDice().getFirst()));
        table.interrupt(0);
        assertEquals(List.of("R3", "B4"), table.board.getDicePool().stream().map(ToolCardTest::text).toList());
        assertTrue(player.getHandDice().isEmpty());
    }

    @Test
    void saysWhyACardCannotBeUsed() {
        start(4);
        assertTrue(table.options(0).getCardProblems()[0].contains("vuoto"));
        table.useTool(0, 0);
        assertRefused();
    }

    @Test
    void cardsCanBeSentAfterTheyAreUsed() throws IOException {
        start(3, "R1 G2 .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..", ".. .. .. .. ..");
        table.useTool(0, 0);
        table.answer(0, 0, 0);
        new ObjectOutputStream(new ByteArrayOutputStream()).writeObject(table.board.getToolCard());
        for (Object event : table.received.getFirst()) new ObjectOutputStream(new ByteArrayOutputStream()).writeObject(event);
    }

    @Test
    void windowUsedByTheTestsHasNoRestrictions() {
        start(0);
        WindowPatternCard window = table.window(0);
        assertTrue(Arrays.stream(window.getMatrix()).flatMap(Arrays::stream)
                .allMatch(c -> c.getColorRestriction() == null && c.getValueRestriction() == 0));
    }
}
