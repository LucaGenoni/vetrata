package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.ControllerEnough;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.TableText;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.dice.BalancedFactoryDice;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.dice.DiceStack;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.web.Seat;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.*;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Whole solo games with random moves, right and wrong: after each one every die is there once, also counting the ones
 * spent, and the screen shows the table of the model. The number of games can be changed with -Dgames.
 */
class SoloGamesTest {
    private static final int GAMES = Integer.getInteger("games", 300);

    @Test
    void randomSoloGamesFollowTheRules() {
        Set<Integer> spent = Collections.synchronizedSet(new HashSet<>());
        IntStream.range(0, GAMES).parallel().forEach(seed -> {
            try {
                spent.add(play(seed));
            } catch (Throwable ex) {
                throw new AssertionError("Seed " + seed + ": " + ex, ex);
            }
        });
        assertTrue(spent.stream().anyMatch(number -> number > 0), "no card was ever paid");
    }

    /**
     * @return the dice spent in the game.
     */
    private static int play(int seed) throws ReflectiveOperationException {
        Random random = new Random(seed);
        Table table = Table.alone(1 + seed % 5, seed);
        GameBoard board = table.board;
        Seat seat = new Seat();
        int read = 0;
        int steps = 0;
        while (table.endings == 0) {
            assertTrue(++steps < 20_000, "the game never ends");
            if (!board.isEveryWindowSet()) table.chooseWindow(0, random.nextInt(-1, 5));
            else move(table, random);
            for (List<EventClient> events = table.received.getFirst(); read < events.size(); read++) seat.receive(events.get(read));
            // the card is taken before the die that pays it
            boolean paying = table.last(0) instanceof SelectDiceFromDraftPool pool && pool.getAllowed() != null;
            check(board, seat.getState(), paying ? 1 : 0);
        }
        assertTrue(board.isOver());
        assertFalse(table.timer.isRunning());
        int points = PointCounter.total(board.getPlayer(0),
                Arrays.stream(board.getObjectivePublicCard()).mapToInt(card -> card.getId()).toArray())
                - 2 * board.getPlayer(0).getPlayerWindowPattern().getNumberOfEmptyCell();
        assertEquals(points, seat.getState().getPodium().lines().getFirst().points().getLast());
        assertEquals(points > board.getTarget(), board.isSoloWon());
        assertEquals(board.isSoloWon(), seat.getState().isSoloWon());
        return board.getSpentDice().size();
    }

    private static void move(Table table, Random random) {
        EventClient request = table.last(0);
        int cards = table.board.getToolCard().length;
        int choice = random.nextInt(100);
        if (choice < 2) table.endTurn(0);
        else if (choice < 8) table.interrupt(0);
        else if (choice < 10) table.send(0, new ControllerEnough());
        else if (choice < 16) table.useTool(0, random.nextInt(cards));
        else if (choice < 20) table.takeDie(0, random.nextInt(4));
        else if (request instanceof SelectCellOfWindow cells) {
            List<int[]> free = new ArrayList<>();
            for (int row = 0; row < 4; row++)
                for (int column = 0; column < 5; column++) if (cells.getCells()[row][column]) free.add(new int[]{row, column});
            if (free.isEmpty()) table.interrupt(0);
            else table.answer(0, free.get(random.nextInt(free.size())));
            if (free.isEmpty() && random.nextBoolean()) table.endTurn(0);
        } else if (request instanceof SelectDiceFromDraftPool) table.answer(0, random.nextInt(-1, 5));
        else if (request instanceof SelectDiceFromRoundTrack) table.answer(0, random.nextInt(-1, 10), random.nextInt(-1, 4));
        else if (request instanceof SelectIncrementOrDecreaseDice) table.answer(0, random.nextInt(-2, 3));
        else if (request instanceof SelectValueDice) table.answer(0, random.nextInt(0, 8));
        else if (request instanceof SelectToolCard) table.useTool(0, random.nextInt(cards));
        else if (choice < 70) table.takeDie(0, random.nextInt(4));
        else if (choice < 90) table.useTool(0, random.nextInt(cards));
        else table.endTurn(0);
    }

    @SuppressWarnings("unchecked")
    private static void check(GameBoard board, GameState screen, int unpaid) throws ReflectiveOperationException {
        Player player = board.getPlayer(0);
        List<Dice> dice = new ArrayList<>(board.isOver() ? List.of() : board.getDicePool());
        for (DiceStack round : board.getRoundTrack()) if (round != null) dice.addAll(round);
        dice.addAll(player.getHandDice());
        if (player.getPlayerWindowPattern() != null) dice.addAll(player.getPlayerWindowPattern().getDice());
        dice.addAll(board.getSpentDice());
        Set<Dice> different = Collections.newSetFromMap(new IdentityHashMap<>());
        different.addAll(dice);
        assertEquals(dice.size(), different.size(), "A die is in two places");
        Field bag = GameBoard.class.getDeclaredField("factoryDice");
        bag.setAccessible(true);
        Field colors = BalancedFactoryDice.class.getDeclaredField("bag");
        colors.setAccessible(true);
        List<DiceColor> all = new ArrayList<>((List<DiceColor>) colors.get(bag.get(board)));
        dice.forEach(die -> all.add(die.getColor()));
        for (DiceColor color : DiceColor.values()) assertEquals(18, Collections.frequency(all, color), color.name());
        long used = Arrays.stream(board.getToolCard()).filter(card -> card.getFavorToken() == 0).count();
        assertEquals(used - unpaid, board.getSpentDice().size(), "one die for each card used");
        if (!board.isEveryWindowSet()) return;
        Cell[][] cells = player.getPlayerWindowPattern().getMatrix();
        for (int row = 0; row < 4; row++)
            for (int column = 0; column < 5; column++) {
                if (row > 0) assertDifferent(cells[row][column], cells[row - 1][column]);
                if (column > 0) assertDifferent(cells[row][column], cells[row][column - 1]);
            }
        assertEquals(TableText.of(board), screen.tableText());
        assertEquals(board.getTarget(), screen.getTarget());
        if (!board.isOver()) assertEquals(board.getCurrentRound() + 1, screen.getRound());
    }

    private static void assertDifferent(Cell one, Cell other) {
        if (one.getDice() == null || other.getDice() == null) return;
        assertNotEquals(one.getDice().getColor(), other.getDice().getColor());
        assertNotEquals(one.getDice().getValue(), other.getDice().getValue());
    }
}
