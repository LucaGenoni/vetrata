package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.Countdown;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageError;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageOk;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.TurnOptions;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.GameRules;
import it.polimi.se2018.model.card.Deck;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * A game without network: keeps the events that each player receives.
 */
class Table implements GameListener {
    static final GameTimes TIMES = new GameTimes(Duration.ofSeconds(90), Duration.ofSeconds(60));

    final ManualTimer timer = new ManualTimer();
    final Controller controller;
    final GameBoard board;
    final List<List<EventClient>> received = new ArrayList<>();
    int endings;

    Table(int players, long seed) {
        for (int i = 0; i < players; i++) received.add(new ArrayList<>());
        String[] names = IntStream.range(0, players).mapToObj(i -> "Player " + i).toArray(String[]::new);
        controller = new Controller(names, this, timer, TIMES, new Random(seed), List.of());
        board = controller.getGameBoard();
        controller.startController();
    }

    /**
     * The solo mode, before the choice of the window.
     */
    static Table alone(int difficulty, long seed) {
        return new Table(1, seed, GameRules.solo(difficulty));
    }

    private Table(int players, long seed, GameRules rules) {
        for (int i = 0; i < players; i++) received.add(new ArrayList<>());
        controller = new Controller(new String[]{"Player 0"}, this, timer, TIMES, new Random(seed), List.of(), rules);
        board = controller.getGameBoard();
        controller.startController();
    }

    /**
     * A game in which all the windows are already chosen and the first tool card is the given one.
     */
    static Table playing(int players, int toolCardId) {
        Table table = new Table(players, 7);
        Deck deck = new Deck(new Random(1));
        ToolCard card;
        do card = deck.drawToolCard();
        while (card.getId() != toolCardId);
        table.board.getToolCard()[0] = card;
        for (int i = 0; i < players; i++) table.chooseWindow(i, 0);
        return table;
    }

    @Override
    public void sendEventToView(EventClient event) {
        received.get(event.getPlayerId()).add(event);
    }

    @Override
    public void gameEnded() {
        endings++;
    }

    EventClient last(int player) {
        return received.get(player).getLast();
    }

    /**
     * Checks that the last answer to the player is of this type.
     */
    void assertLast(int player, Class<? extends EventClient> type) {
        EventClient last = last(player);
        String detail = last instanceof MessageError error ? error.getMessage() : "";
        assertEquals(type, last.getClass(), detail);
    }

    long count(int player, Class<? extends EventClient> type) {
        return received.get(player).stream().filter(type::isInstance).count();
    }

    int lastCountdown(int player) {
        return received.get(player).stream().filter(Countdown.class::isInstance).map(Countdown.class::cast)
                .reduce((_, next) -> next).orElseThrow().getSeconds();
    }

    WindowPatternCard window(int player) {
        return board.getPlayer(player).getPlayerWindowPattern();
    }

    int current() {
        return board.getIndexCurrentPlayer();
    }

    void send(int player, EventController event) {
        event.setPlayerId(player);
        controller.sendEventToController(event);
    }

    void chooseWindow(int player, int index) {
        ControllerSelectInitialWindowPatternCard event = new ControllerSelectInitialWindowPatternCard();
        event.setSelectedIndex(index);
        send(player, event);
    }

    void endTurn(int player) {
        send(player, new ControllerEndTurn());
    }

    void placeDie(int player) {
        send(player, new ControllerMoveDrawAndPlaceDie());
    }

    void takeDie(int player, int index) {
        send(player, new ControllerMoveDrawAndPlaceDie(index));
    }

    TurnOptions options(int player) {
        return received.get(player).stream().filter(TurnOptions.class::isInstance).map(TurnOptions.class::cast)
                .reduce((_, next) -> next).orElseThrow();
    }

    void useTool(int player, int index) {
        ControllerSelectToolCard event = new ControllerSelectToolCard();
        event.setIndexToolCard(index);
        send(player, event);
    }

    /**
     * Goes back until the player has to choose a move.
     */
    void interruptAll(int player) {
        do interrupt(player);
        while (!(last(player) instanceof MessageOk || last(player) instanceof MessageError));
    }

    void changeBreak(int player, boolean start) {
        send(player, new ControllerBreak(start));
    }

    void interrupt(int player) {
        send(player, new ControllerUndoDiceInsert());
    }

    void answer(int player, int... info) {
        ControllerInfoEffect event = new ControllerInfoEffect();
        event.setInfo(info);
        send(player, event);
    }
}
