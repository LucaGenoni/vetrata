package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameBreak;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.*;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.BalancedFactoryDice;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.dice.DiceStack;
import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.web.Seat;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Plays whole games with random moves, right and wrong, and after each one checks that no die is lost, that the windows
 * respect the rules and that a client that only listens to the events sees the same game as the server.
 * The number of games can be changed with -Dgames.
 */
class RandomGamesTest {
    private static final int GAMES = Integer.getInteger("games", 300);

    @Test
    void randomGamesFollowTheRules() {
        IntStream.range(0, GAMES).parallel().forEach(seed -> {
            try {
                new Game(seed).play();
            } catch (Throwable ex) {
                throw new AssertionError("Seed " + seed + ": " + ex, ex);
            }
        });
    }

    private static class Game {
        private final Random random;
        private final int players;
        private final Table table;
        private final GameBoard board;
        private final Mirror[] mirrors;
        private final Seat[] seats;
        private final boolean[] online;
        private final int[] read;
        private String turn;
        private String beginning;
        private int breakOwner = GameBreak.NOBODY;

        Game(long seed) {
            random = new Random(seed);
            players = 2 + random.nextInt(5);
            table = new Table(players, seed);
            board = table.board;
            mirrors = new Mirror[players];
            Arrays.setAll(mirrors, i -> new Mirror());
            seats = new Seat[players];
            Arrays.setAll(seats, i -> new Seat());
            online = new boolean[players];
            Arrays.fill(online, true);
            read = new int[players];
        }

        void play() throws ReflectiveOperationException {
            int steps = 0;
            while (table.endings == 0) {
                assertTrue(++steps < 20_000, "the game never ends");
                step();
                check();
            }
            if (board.isOver()) checkPodium();
            for (int i = 0; i < players; i++) if (online[i]) table.assertLast(i, EndGame.class);
        }

        private void step() {
            int choice = random.nextInt(1000);
            if (choice < 3) disconnect(random.nextInt(players));
            else if (choice < 20) reconnect(random.nextInt(players));
            else if (choice < 30) table.timer.expire();
            else if (choice < 40 || breakOwner >= 0 && choice < 200) changeBreak();
            else if (!board.isEveryWindowSet()) table.chooseWindow(random.nextInt(players), random.nextInt(-1, 5));
            else if (choice < 80) move(random.nextInt(players));
            else move(table.current());
        }

        private void disconnect(int player) {
            if (!online[player]) return;
            online[player] = false;
            table.controller.playerDown(player);
        }

        private void reconnect(int player) {
            if (online[player]) return;
            online[player] = true;
            mirrors[player] = new Mirror();
            seats[player] = new Seat();
            read[player] = table.received.get(player).size();
            table.controller.playerUp(player);
        }

        private void move(int player) {
            if (!online[player]) return;
            EventClient request = table.last(player);
            if (player == table.current() && !board.isStopGame()) checkTheBeginning(player);
            if (random.nextInt(100) < 25) {
                changeMind(player);
                return;
            }
            int choice = random.nextInt(100);
            if (choice < 4) table.endTurn(player);
            else if (choice < 12) table.interrupt(player);
            else if (choice < 14) table.send(player, new ControllerEnough());
            else if (request instanceof SelectCellOfWindow cells) chooseCell(player, cells.getCells());
            else if (request instanceof SelectDiceFromDraftPool) table.answer(player, random.nextInt(-1, 14));
            else if (request instanceof SelectDiceFromRoundTrack) table.answer(player, random.nextInt(-1, 10), random.nextInt(-1, 5));
            else if (request instanceof SelectIncrementOrDecreaseDice) table.answer(player, random.nextInt(-2, 3));
            else if (request instanceof SelectValueDice) table.answer(player, random.nextInt(0, 8));
            else if (request instanceof SelectToolCard) table.useTool(player, random.nextInt(-1, 4));
            else if (choice < 20) table.placeDie(player);
            else if (choice < 50) table.takeDie(player, random.nextInt(-1, 14));
            else if (choice < 85) table.send(player, new ControllerMoveUseToolCard());
            else table.endTurn(player);
        }

        /**
         * As the clients do: a card or another die is touched at any moment, also with a die in hand.
         */
        private void changeMind(int player) {
            int choice = random.nextInt(100);
            if (choice < 50) table.useTool(player, random.nextInt(3));
            else if (choice < 95) table.takeDie(player, random.nextInt(13));
            else table.placeDie(player);
        }

        /**
         * The cells shown as free are exactly the ones that the game accepts.
         */
        private void chooseCell(int player, boolean[][] cells) {
            int row = random.nextInt(-1, 5);
            int column = random.nextInt(-1, 6);
            boolean allowed = row >= 0 && row < 4 && column >= 0 && column < 5 && cells[row][column];
            long errors = table.count(player, MessageError.class);
            table.answer(player, row, column);
            assertEquals(allowed ? errors : errors + 1, table.count(player, MessageError.class));
        }

        /**
         * Going back, a turn is again as it was at the beginning, whatever was done in the meantime.
         */
        private void checkTheBeginning(int index) {
            Player player = board.getPlayer(index);
            if (player.isHasDrawNewDice() || player.isHasUsedToolCard() || !player.getHandDice().isEmpty()) return;
            String now = board.getCurrentRound() + "/" + board.getCurrentTurn();
            if (now.equals(turn)) assertEquals(beginning, stateOf(board));
            turn = now;
            beginning = stateOf(board);
        }

        private void changeBreak() {
            int player = random.nextInt(players);
            if (online[player]) table.changeBreak(player, breakOwner < 0);
            breakOwner = table.received.get(player).stream().filter(GameBreak.class::isInstance)
                    .map(GameBreak.class::cast).reduce((_, next) -> next).map(GameBreak::getOwner).orElse(breakOwner);
        }

        private void check() throws ReflectiveOperationException {
            assertEveryDieIsThereOnce();
            for (int i = 0; i < players; i++) {
                WindowPatternCard window = board.getPlayer(i).getPlayerWindowPattern();
                if (window != null) assertNoTwinNeighbours(window.getMatrix());
                List<EventClient> events = table.received.get(i);
                for (; read[i] < events.size(); read[i]++) {
                    mirrors[i].receive(events.get(read[i]));
                    seats[i].receive(events.get(read[i]));
                }
                // nobody is told about a turn after the last one
                if (board.isOver()) mirrors[i].turn = board.getCurrentRound() + "/" + board.getCurrentTurn();
                if (online[i]) {
                    assertEquals(stateOf(board), mirrors[i].state());
                    assertScreenShowsEveryDieOnce(seats[i].getState());
                }
            }
        }

        /**
         * There are 18 dice for each color, 22 with 5 players and 26 with 6, and no die is in two places.
         */
        @SuppressWarnings("unchecked")
        private void assertEveryDieIsThereOnce() throws ReflectiveOperationException {
            List<Dice> table = diceOnTheTable();
            Set<Dice> different = Collections.newSetFromMap(new IdentityHashMap<>());
            different.addAll(table);
            assertEquals(table.size(), different.size(), "A die is in two places");
            Field bag = GameBoard.class.getDeclaredField("factoryDice");
            bag.setAccessible(true);
            Field colors = BalancedFactoryDice.class.getDeclaredField("bag");
            colors.setAccessible(true);
            List<DiceColor> all = new ArrayList<>((List<DiceColor>) colors.get(bag.get(board)));
            table.forEach(die -> all.add(die.getColor()));
            int forColor = players == 5 ? 22 : players == 6 ? 26 : 18;
            for (DiceColor color : DiceColor.values()) assertEquals(forColor, Collections.frequency(all, color), color.name());
        }

        private List<Dice> diceOnTheTable() {
            // after the last round the draft pool is on the round track
            List<Dice> dice = new ArrayList<>(board.isOver() ? List.of() : board.getDicePool());
            for (DiceStack round : board.getRoundTrack()) if (round != null) dice.addAll(round);
            for (Player player : board.getPlayer()) {
                dice.addAll(player.getHandDice());
                if (player.getPlayerWindowPattern() != null) dice.addAll(player.getPlayerWindowPattern().getDice());
            }
            return dice;
        }

        /**
         * What the player sees, with the same code of the window and of the page.
         */
        private void assertScreenShowsEveryDieOnce(GameState screen) {
            List<Die> shown = new ArrayList<>(screen.getDraftPool());
            screen.getRoundTrack().forEach(shown::addAll);
            screen.getPlayers().forEach(player -> {
                shown.addAll(player.hand());
                if (player.window() != null) player.window().rows().forEach(row -> row.stream()
                        .map(cell -> cell.die()).filter(Objects::nonNull).forEach(shown::add));
            });
            assertEquals(sorted(diceOnTheTable().stream().map(die -> new Die(die.getValue(), die.getColor())).toList()), sorted(shown));
        }

        private static List<String> sorted(List<Die> dice) {
            return dice.stream().map(Die::toString).sorted().toList();
        }

        private void assertNoTwinNeighbours(Cell[][] cells) {
            for (int row = 0; row < 4; row++)
                for (int column = 0; column < 5; column++) {
                    if (row > 0) assertDifferent(cells[row][column], cells[row - 1][column]);
                    if (column > 0) assertDifferent(cells[row][column], cells[row][column - 1]);
                }
        }

        private void assertDifferent(Cell one, Cell other) {
            if (one.getDice() == null || other.getDice() == null) return;
            assertNotEquals(one.getDice().getColor(), other.getDice().getColor());
            assertNotEquals(one.getDice().getValue(), other.getDice().getValue());
        }

        /**
         * The points of the podium, in decreasing order, must be the ones counted by {@link PointCounter}.
         */
        private void checkPodium() {
            int reader = IntStream.range(0, players).filter(i -> online[i]).findFirst().orElse(-1);
            if (reader < 0) return; //the last one has left just before the end
            UpdateStatPodium podium = table.received.get(reader).stream().filter(UpdateStatPodium.class::isInstance)
                    .map(UpdateStatPodium.class::cast).findFirst().orElseThrow();
            int[][] ranking = podium.getSortedPlayer();
            assertEquals(players, Arrays.stream(ranking).map(row -> row[0]).distinct().count());
            int[] ids = Arrays.stream(board.getObjectivePublicCard()).mapToInt(card -> card.getId()).toArray();
            for (int i = 0; i < players; i++) {
                Player player = board.getPlayer(ranking[i][0]);
                int total = ranking[i][ranking[i].length - 1];
                assertEquals(PointCounter.total(player, ids), total);
                if (i > 0) assertTrue(ranking[i - 1][ranking[i].length - 1] >= total);
            }
        }
    }

    /**
     * What a client knows, built only from the events.
     */
    private static class Mirror {
        private final Map<Integer, String[][]> windows = new TreeMap<>();
        private final Map<Integer, String> hands = new TreeMap<>();
        private final Map<Integer, Integer> tokens = new TreeMap<>();
        private final Map<Integer, String> rounds = new TreeMap<>();
        private int[] costs;
        private String pool = "[]";
        private String turn;

        void receive(EventClient event) {
            switch (event) {
                case UpdateSingleWindow e -> windows.put(e.getIndexPlayer(), texts(e.getWindowPatternCard()));
                case UpdateSingleCell e -> windows.get(e.getIndexPlayer())[e.getLine()][e.getColumn()] = String.valueOf(e.getDice());
                case UpdateSinglePlayerHand e -> hands.put(e.getIndexPlayer(), e.getHandPlayer().toString());
                case UpdateSinglePlayerToken e -> tokens.put(e.getIndexInGame(), e.getFavorToken());
                case UpdateDicePool e -> pool = e.getDicePool().toString();
                case UpdateInfoCurrentTurn e -> turn = e.getCurrentRound() + "/" + e.getCurrentTurn();
                case UpdateSingleTurnRoundTrack e -> rounds.put(e.getIndexRound(), e.getRoundDice().toString());
                case UpdateInitDimRound e -> {
                    for (int i = 0; i < e.getRoundTrack().length; i++)
                        if (e.getRoundTrack(i) != null) rounds.put(i, e.getRoundTrack(i).toString());
                }
                case UpdateAllToolCard e -> costs = Arrays.stream(e.getToolCard()).mapToInt(ToolCard::getFavorToken).toArray();
                case UpdateSingleToolCardCost e -> costs[e.getIndexToolCard()] = e.getCostToolCard();
                default -> {
                }
            }
        }

        static String[][] texts(WindowPatternCard window) {
            return Arrays.stream(window.getMatrix())
                    .map(row -> Arrays.stream(row).map(cell -> String.valueOf(cell.getDice())).toArray(String[]::new))
                    .toArray(String[][]::new);
        }

        String state() {
            String cells = windows.entrySet().stream().map(e -> e.getKey() + Arrays.deepToString(e.getValue()))
                    .collect(Collectors.joining());
            Map<Integer, String> fullHands = new TreeMap<>(hands);
            for (Integer player : windows.keySet()) fullHands.putIfAbsent(player, "[]");
            return cells + fullHands + tokens + rounds + Arrays.toString(costs) + (turn == null ? "" : pool + turn);
        }
    }

    private static String stateOf(GameBoard board) {
        Mirror real = new Mirror();
        for (int i = 0; i < board.getPlayer().length; i++) {
            Player player = board.getPlayer(i);
            if (player.getPlayerWindowPattern() == null) continue;
            real.windows.put(i, Mirror.texts(player.getPlayerWindowPattern()));
            real.hands.put(i, player.getHandDice().toString());
            real.tokens.put(i, player.getFavorToken());
        }
        for (int i = 0; i < board.getRoundTrack().length; i++)
            if (board.getRoundTrack()[i] != null) real.rounds.put(i, board.getRoundTrack()[i].toString());
        real.costs = Arrays.stream(board.getToolCard()).mapToInt(ToolCard::getFavorToken).toArray();
        if (board.isEveryWindowSet()) {
            real.pool = board.getDicePool().toString();
            real.turn = board.getCurrentRound() + "/" + board.getCurrentTurn();
        }
        return real.state();
    }
}
