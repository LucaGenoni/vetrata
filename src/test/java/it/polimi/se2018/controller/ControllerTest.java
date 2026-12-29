package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameBreak;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdateCurrentPoint;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdatePublicPoint;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdateStatPodium;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.ControllerEndTurn;
import it.polimi.se2018.model.dice.Dice;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ControllerTest {
    private static final int HAMMER = 6;

    @Test
    void gameStartsWhenEveryoneHasAWindow() {
        Table table = new Table(2, 1);
        table.assertLast(0, SelectInitialWindowPatternCard.class);
        table.placeDie(0);
        table.assertLast(0, SelectInitialWindowPatternCard.class);
        table.chooseWindow(0, 4);
        table.assertLast(0, SelectInitialWindowPatternCard.class);
        assertNull(table.window(0));
        table.chooseWindow(0, 3);
        table.chooseWindow(0, 1);
        assertInstanceOf(MessageError.class, table.last(0));
        assertEquals(0, table.count(0, InitialEnded.class));
        table.chooseWindow(1, 0);
        table.assertLast(0, StartPlayerTurn.class);
        table.assertLast(1, WaitYourTurn.class);
        assertEquals(5, table.board.getDicePool().size());
        assertEquals(table.window(0).getDifficulty(), table.board.getPlayer(0).getFavorToken());
    }

    @Test
    void whoDoesNotChooseInTimeGetsTheFirstWindow() {
        Table table = new Table(3, 1);
        table.chooseWindow(1, 2);
        table.timer.expire();
        assertTrue(table.board.isEveryWindowSet());
        table.assertLast(0, StartPlayerTurn.class);
    }

    @Test
    void turnsGoForwardAndThenBackward() {
        Table table = Table.playing(3, HAMMER);
        List<Integer> order = new ArrayList<>();
        for (int i = 0; i < 12; i++) {
            order.add(table.current());
            table.endTurn(table.current());
        }
        assertEquals(List.of(0, 1, 2, 2, 1, 0, 1, 2, 0, 0, 2, 1), order);
    }

    @Test
    void onlyTheCurrentPlayerMoves() {
        Table table = Table.playing(2, HAMMER);
        table.placeDie(1);
        assertInstanceOf(MessageError.class, table.last(1));
        table.endTurn(1);
        assertEquals(0, table.current());
        table.useTool(1, 0);
        table.answer(1, 0);
        assertTrue(table.board.getPlayer(1).getHandDice().isEmpty());
    }

    @Test
    void placesOnlyOneDieForEachTurn() {
        Table table = Table.playing(2, HAMMER);
        table.placeDie(0);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        table.answer(0, 9);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        table.answer(0, 0);
        table.assertLast(0, SelectCellOfWindow.class);
        table.answer(0, 1, 1);
        table.assertLast(0, SelectCellOfWindow.class);
        assertEquals(1, table.count(0, MessageError.class) - 1);
        placeSomewhere(table, 0);
        table.assertLast(0, MessageOk.class);
        assertEquals(1, table.window(0).getNumberOfCellWithDice());
        table.placeDie(0);
        assertInstanceOf(MessageError.class, table.last(0));
        assertEquals(4, table.board.getDicePool().size());
    }

    @Test
    void theDieNotPlacedGoesBackToTheDraftPool() {
        Table table = Table.playing(2, HAMMER);
        table.placeDie(0);
        table.answer(0, 0);
        table.interrupt(0);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        table.interrupt(0);
        table.assertLast(0, MessageOk.class);
        assertEquals(5, table.board.getDicePool().size());
        table.placeDie(0);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        table.answer(0, 0);
        table.endTurn(0);
        assertEquals(5, table.board.getDicePool().size());
        assertTrue(table.board.getPlayer(0).getHandDice().isEmpty());
    }

    @Test
    void malformedAnswersAreRefused() {
        Table table = Table.playing(2, HAMMER);
        table.answer(0, 1);
        table.placeDie(0);
        table.answer(0);
        table.answer(0, 1, 2, 3);
        table.answer(0, (int[]) null);
        table.answer(0, -1);
        table.answer(0, Integer.MAX_VALUE);
        table.assertLast(0, SelectDiceFromDraftPool.class);
        table.useTool(0, -1);
        table.useTool(0, 3);
        assertInstanceOf(MessageError.class, table.last(0));
    }

    @Test
    void timeoutEndsTheTurn() {
        Table table = Table.playing(2, HAMMER);
        table.placeDie(0);
        table.timer.expire();
        assertEquals(1, table.count(0, MoveTimeoutExpired.class));
        assertEquals(1, table.current());
        assertTrue(table.timer.isRunning());
    }

    @Test
    void aMoveOfAnExpiredTurnIsIgnored() {
        Table table = Table.playing(2, HAMMER);
        table.endTurn(0);
        ControllerEndTurn late = new ControllerEndTurn();
        late.setTurn(((StartPlayerTurn) table.last(1)).getTurn());
        table.timer.expire();
        // the last player of the round plays two turns in a row
        assertEquals(1, table.current());
        table.send(1, late);
        assertEquals(1, table.current());
        table.assertLast(1, StartPlayerTurn.class);
        table.endTurn(1);
        assertEquals(0, table.current());
    }

    @Test
    void whoIsMissingIsWaitedForOnlyInTheirTurn() {
        Table table = Table.playing(3, HAMMER);
        table.controller.playerDown(1);
        assertEquals(0, table.current());
        assertEquals(90, table.lastCountdown(0));
        table.takeDie(0, 0);
        placeSomewhere(table, 0);
        table.endTurn(0);
        assertEquals(1, table.current());
        assertEquals(60, table.lastCountdown(0));
        table.timer.expire();
        assertEquals(2, table.current());
        assertEquals(90, table.lastCountdown(0));
        // already waited for: the next turns pass at once
        table.endTurn(2);
        table.endTurn(2);
        assertEquals(0, table.current());
        table.received.get(1).clear();
        table.controller.playerUp(1);
        table.assertLast(1, WaitYourTurn.class);
        assertEquals(1, table.count(1, StartGame.class));
        table.endTurn(0);
        assertEquals(1, table.current());
        table.assertLast(1, StartPlayerTurn.class);
    }

    @Test
    void whoComesBackInTimeGoesOnFromTheSameMove() {
        Table table = Table.playing(2, HAMMER);
        table.takeDie(0, 0);
        table.controller.playerDown(0);
        assertEquals(60, table.lastCountdown(1));
        table.controller.playerUp(0);
        assertEquals(0, table.current());
        assertEquals(90, table.lastCountdown(1));
        table.assertLast(0, SelectCellOfWindow.class);
        placeSomewhere(table, 0);
        assertEquals(1, table.window(0).getNumberOfCellWithDice());
    }

    @Test
    void disconnectionDuringTheChoiceOfTheWindow() {
        Table table = new Table(3, 1);
        table.controller.playerDown(2);
        table.chooseWindow(0, 0);
        table.chooseWindow(1, 0);
        assertNull(table.window(2));
        table.controller.playerUp(2);
        table.assertLast(2, SelectInitialWindowPatternCard.class);
        table.controller.playerDown(2);
        table.timer.expire();
        table.assertLast(0, StartPlayerTurn.class);
    }

    @Test
    void theLastConnectedPlayerWinsIfNobodyComesBack() {
        Table table = Table.playing(3, HAMMER);
        table.controller.playerDown(0);
        table.controller.playerDown(0);
        table.controller.playerDown(2);
        assertEquals(60, table.lastCountdown(1));
        table.timer.expire();
        table.assertLast(1, StartPlayerTurn.class);
        table.endTurn(1);
        assertEquals(0, table.endings);
        table.timer.expire();
        assertEquals(1, table.endings);
        assertEquals(1, table.received.get(1).stream()
                .filter(e -> e instanceof MessageOk ok && ok.getMessageConfirm().contains("hai vinto")).count());
        assertFalse(table.timer.isRunning());
        table.controller.playerDown(1);
        table.endTurn(1);
        assertEquals(1, table.endings);
    }

    @Test
    void anotherDieCanBeTakenInsteadOfTheOneInHand() {
        Table table = Table.playing(2, HAMMER);
        List<Dice> pool = List.copyOf(table.board.getDicePool());
        table.takeDie(0, 1);
        table.assertLast(0, SelectCellOfWindow.class);
        assertSame(pool.get(1), table.board.getPlayer(0).getHandDice().getFirst());
        // the pool is now without the die in hand
        table.takeDie(0, 1);
        assertSame(pool.get(2), table.board.getPlayer(0).getHandDice().getFirst());
        table.interrupt(0);
        assertEquals(pool, table.board.getDicePool());
        table.takeDie(0, 9);
        assertInstanceOf(MessageError.class, table.last(0));
        assertEquals(pool, table.board.getDicePool());
    }

    @Test
    void afterPlacingADieThereIsNoOtherToTake() {
        Table table = Table.playing(2, HAMMER);
        assertFalse(table.options(0).getDice().isEmpty());
        table.takeDie(0, 0);
        assertEquals(TurnOptions.Back.DIE_TO_POOL, table.options(0).getBack());
        assertFalse(table.options(0).getDice().isEmpty());
        placeSomewhere(table, 0);
        assertTrue(table.options(0).getDice().isEmpty());
        assertEquals(TurnOptions.Back.DIE_TO_HAND, table.options(0).getBack());
    }

    @Test
    void untilTheEndOfTheTurnAPlacedDieCanBeTakenBack() {
        Table table = Table.playing(2, HAMMER);
        List<Dice> pool = List.copyOf(table.board.getDicePool());
        table.takeDie(0, 0);
        placeSomewhere(table, 0);
        table.interrupt(0);
        table.assertLast(0, SelectCellOfWindow.class);
        assertEquals(0, table.window(0).getNumberOfCellWithDice());
        placeSomewhere(table, 0);
        assertEquals(1, table.window(0).getNumberOfCellWithDice());
        table.interruptAll(0);
        assertEquals(pool, table.board.getDicePool());
        assertFalse(table.board.getPlayer(0).isHasPlaceANewDice());
        table.interrupt(0);
        assertInstanceOf(MessageError.class, table.last(0));

        table.takeDie(0, 0);
        placeSomewhere(table, 0);
        table.endTurn(0);
        table.interrupt(0);
        table.interrupt(1);
        assertInstanceOf(MessageError.class, table.last(1));
        assertEquals(1, table.window(0).getNumberOfCellWithDice());
    }

    @Test
    void thePointsAreTheOnesOfTheWindow() {
        Table table = Table.playing(2, HAMMER);
        table.takeDie(0, 0);
        SelectCellOfWindow request = (SelectCellOfWindow) table.last(0);
        int before = points(table);
        table.answer(0, 0, 0);
        int[] gain = request.getGains()[0][0];
        assertEquals(gain[gain.length - 1], points(table) - before);
        table.interrupt(0);
        assertEquals(before, points(table));
        assertEquals(0, table.received.get(1).stream().filter(UpdateCurrentPoint.class::isInstance)
                .filter(event -> ((UpdateCurrentPoint) event).getInfo(0) != 1).count(), "The points are secret");
    }

    @Test
    void theOthersSeeThePointsWithoutThePrivateObjective() {
        Table table = Table.playing(2, HAMMER);
        table.takeDie(0, 0);
        table.answer(0, 0, 0);
        int[] own = table.received.getFirst().stream().filter(UpdateCurrentPoint.class::isInstance)
                .map(UpdateCurrentPoint.class::cast).reduce((_, next) -> next).orElseThrow().getInfo();
        UpdatePublicPoint seen = table.received.get(1).stream().filter(UpdatePublicPoint.class::isInstance)
                .map(UpdatePublicPoint.class::cast).reduce((_, next) -> next).orElseThrow();
        assertEquals(0, seen.getIndexPlayer());
        assertEquals(own[own.length - 1] - own[1], seen.getPoints());
        assertEquals(table.board.getObjectivePublicCard().length, seen.getSources().length, "The private objective is not there");
    }

    private static int points(Table table) {
        int[] info = table.received.getFirst().stream().filter(UpdateCurrentPoint.class::isInstance)
                .map(UpdateCurrentPoint.class::cast).reduce((_, next) -> next).orElseThrow().getInfo();
        return info[info.length - 1];
    }

    private static int breakOwner(Table table, int player) {
        return table.received.get(player).stream().filter(GameBreak.class::isInstance).map(GameBreak.class::cast)
                .reduce((_, next) -> next).orElseThrow().getOwner();
    }

    @Test
    void aBreakStopsTheTimeAndTheMoveGoesOnFromWhereItWas() {
        Table table = Table.playing(2, HAMMER);
        table.takeDie(0, 0);
        table.changeBreak(1, true);
        assertEquals(1, breakOwner(table, 0));
        assertEquals(300, table.lastCountdown(0));
        table.answer(0, 0, 0);
        assertInstanceOf(MessageError.class, table.last(0));
        assertEquals(0, table.window(0).getNumberOfCellWithDice());
        table.changeBreak(0, false);
        assertInstanceOf(MessageError.class, table.last(0));
        table.changeBreak(1, false);
        assertEquals(GameBreak.NOBODY, breakOwner(table, 0));
        assertEquals(90, table.lastCountdown(0));
        table.assertLast(0, SelectCellOfWindow.class);
        placeSomewhere(table, 0);
        assertEquals(1, table.window(0).getNumberOfCellWithDice());
        table.timer.expire();
        assertEquals(1, table.current());
    }

    @Test
    void whoLosesTheConnectionDuringTheBreakFindsTheTurnAgain() {
        Table table = Table.playing(2, HAMMER);
        table.changeBreak(0, true);
        table.controller.playerDown(0);
        assertEquals(0, table.current());
        table.controller.playerUp(0);
        assertEquals(0, breakOwner(table, 0));
        table.changeBreak(0, false);
        table.assertLast(0, StartPlayerTurn.class);
        assertEquals(0, table.current());
    }

    @Test
    void theBreakEndsByItself() {
        Table table = Table.playing(3, HAMMER);
        table.changeBreak(0, true);
        table.controller.playerDown(0);
        table.timer.expire();
        assertEquals(GameBreak.NOBODY, breakOwner(table, 1));
        assertEquals(0, table.current());
        assertEquals(60, table.lastCountdown(1));
        table.timer.expire();
        assertEquals(1, table.current());
        table.changeBreak(1, true);
        table.controller.playerDown(1);
        table.timer.expire();
        assertEquals(1, table.current());
        assertEquals(60, table.lastCountdown(2));
    }

    @Test
    void aBreakDuringTheChoiceOfTheWindows() {
        Table table = new Table(2, 1);
        table.chooseWindow(0, 0);
        table.changeBreak(1, true);
        table.chooseWindow(1, 0);
        assertNull(table.window(1));
        table.changeBreak(1, false);
        table.assertLast(1, SelectInitialWindowPatternCard.class);
        table.chooseWindow(1, 0);
        table.assertLast(0, StartPlayerTurn.class);
    }

    @Test
    void withoutPlayersTheGameWaitsAndThenEnds() {
        Table table = Table.playing(2, HAMMER);
        table.controller.playerDown(0);
        table.controller.playerDown(1);
        table.timer.expire();
        assertEquals(0, table.endings);
        table.timer.expire();
        assertEquals(1, table.endings);
    }

    @Test
    void gameLastsTenRounds() {
        Table table = Table.playing(4, HAMMER);
        for (int i = 0; i < 80; i++) {
            assertEquals(0, table.endings);
            table.endTurn(table.current());
        }
        assertEquals(1, table.endings);
        for (int i = 0; i < 4; i++) {
            assertEquals(1, table.count(i, UpdateCurrentPoint.class), "Nobody has placed anything");
            assertEquals(1, table.count(i, UpdateStatPodium.class));
            table.assertLast(i, EndGame.class);
        }
        assertFalse(table.timer.isRunning());
    }

    /**
     * Tries all the cells until the die in hand is placed.
     */
    static void placeSomewhere(Table table, int player) {
        for (int row = 0; row < 4; row++)
            for (int column = 0; column < 5; column++)
                if (!table.board.getPlayer(player).getHandDice().isEmpty()) table.answer(player, row, column);
    }
}
