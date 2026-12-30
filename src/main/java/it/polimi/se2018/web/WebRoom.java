package it.polimi.se2018.web;

import it.polimi.se2018.controller.Controller;
import it.polimi.se2018.controller.GameListener;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.model.GameRules;
import it.polimi.se2018.network.server.Nicknames;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.utils.Timer;

import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A room inside a web page: the players are seats and each one receives the whole view of the game at every change.
 * A seat keeps its number until the end, while the position in the game counts only the seats taken.
 * Everything runs on the only thread of the page.
 */
public class WebRoom implements GameListener {

    /**
     * Who shows the game to the players.
     */
    public interface ViewListener {
        /**
         * @param view the view of the player in that seat, in JSON.
         */
        void show(int seat, String view);
    }

    /**
     * A seat of this room, that is kept even without a connection.
     */
    private static class PageSeat extends Seat {
        private final String name;
        private boolean online = true;

        PageSeat(String name) {
            this.name = name;
        }
    }

    private static final Logger LOGGER = Logger.getLogger(WebRoom.class.getName());

    private final RoomSettings settings;
    private final Timer timer;
    private final ViewListener listener;
    private final PageSeat[] seats;
    private List<PageSeat> players = List.of();
    private Controller controller;

    public WebRoom(RoomSettings settings, Timer timer, ViewListener listener) {
        this.settings = settings;
        this.timer = new NotifyingTimer(timer, this::showAll);
        this.listener = listener;
        seats = new PageSeat[settings.maxPlayers()];
    }

    //------------------------------------------------------------------------------------------------------------------
    // BEFORE THE GAME
    //------------------------------------------------------------------------------------------------------------------

    /**
     * @return the seat.
     * @throws IllegalArgumentException if the player can't enter, with the reason.
     */
    public int join(String requestedName) {
        if (controller != null) throw new IllegalArgumentException("La partita è già iniziata.");
        int seat = Arrays.asList(seats).indexOf(null);
        if (seat < 0) throw new IllegalArgumentException("La stanza è piena.");
        String name = Nicknames.normalize(requestedName, this::isTaken);
        String problem = Nicknames.problemOf(name);
        if (problem != null) throw new IllegalArgumentException(problem);
        if (isTaken(name)) throw new IllegalArgumentException(Nicknames.TAKEN);
        seats[seat] = new PageSeat(name);
        seatsChanged();
        return seat;
    }

    private boolean isTaken(String name) {
        return players.stream().anyMatch(player -> player.name.equalsIgnoreCase(name));
    }

    public void leave(int seat) {
        if (controller != null || find(seat) == null) return;
        seats[seat] = null;
        seatsChanged();
    }

    private void seatsChanged() {
        players = Arrays.stream(seats).filter(Objects::nonNull).toList();
        String[] names = players.stream().map(player -> player.name).toArray(String[]::new);
        for (int i = 0; i < names.length; i++) {
            players.get(i).setState(Seat.lobby(i, names));
        }
        showAll();
    }

    public String start() {
        return start(new Random());
    }

    /**
     * @param seed decides the cards and the dice, see {@link SeededRandom}: with it the same moves give the same game.
     */
    public String start(String seed) {
        return start(new SeededRandom(seed));
    }

    /**
     * Starts the solo mode: the room has one player.
     *
     * @param difficulty see {@link GameRules#solo(int)}.
     * @param seed       32 bytes in hexadecimal, or empty for any game.
     * @return why the game can't start, null if it is started.
     */
    public String startSolo(int difficulty, String seed) {
        if (controller != null) return "La partita è già iniziata.";
        if (players.size() != 1) return "Il solitario è per una persona sola.";
        GameRules rules;
        try {
            rules = GameRules.solo(difficulty);
        } catch (IllegalArgumentException ex) {
            return ex.getMessage();
        }
        begin(seed.isEmpty() ? new Random() : new SeededRandom(seed), rules);
        return null;
    }

    /**
     * @return why the game can't start, null if it is started.
     */
    private String start(Random random) {
        if (controller != null) return "La partita è già iniziata.";
        if (players.size() < RoomSettings.MIN_PLAYERS)
            return "Servono almeno " + RoomSettings.MIN_PLAYERS + " giocatori.";
        begin(random, GameRules.forPlayers(players.size()));
        return null;
    }

    private void begin(Random random, GameRules rules) {
        String[] names = players.stream().map(player -> player.name).toArray(String[]::new);
        controller = new Controller(names, this, timer, settings.game(), random, List.of(), rules);
        controller.startController();
        showAll();
    }

    //------------------------------------------------------------------------------------------------------------------
    // DURING THE GAME
    //------------------------------------------------------------------------------------------------------------------

    /**
     * The action comes from the page of another player, so it can be anything.
     */
    public void action(int seat, String json) {
        PageSeat player = find(seat);
        if (player == null || !player.online) return;
        try {
            play(player, ActionReader.read(json));
        } catch (IllegalArgumentException ex) {
            player.refuse(ex.getMessage());
        }
        showAll();
    }

    private void play(PageSeat player, EventController event) {
        player.startMove();
        if (controller != null) {
            event.setPlayerId(players.indexOf(player));
            sendToController(event);
        }
        player.endMove();
    }

    private void sendToController(EventController event) {
        try {
            controller.sendEventToController(event);
        } catch (RuntimeException ex) {
            // the same as the server does: a wrong event must not stop the game
            LOGGER.log(Level.FINE, "Event refused", ex);
        }
    }

    /**
     * The connection of the player is lost, the seat is kept.
     */
    public void down(int seat) {
        PageSeat player = find(seat);
        if (controller == null || player == null || !player.online) return;
        player.online = false;
        player.getState().answered();
        tellConnection(player);
        controller.playerDown(players.indexOf(player));
        showAll();
    }

    public void up(int seat) {
        PageSeat player = find(seat);
        if (controller == null || player == null || player.online) return;
        player.online = true;
        tellConnection(player);
        controller.playerUp(players.indexOf(player));
        showAll();
    }

    private void tellConnection(PageSeat changed) {
        for (PageSeat player : players)
            player.getState().visit(new UpdatePlayerConnectionDuringGame(changed.name, changed.online));
    }

    private PageSeat find(int seat) {
        return seat < 0 || seat >= seats.length ? null : seats[seat];
    }

    //------------------------------------------------------------------------------------------------------------------
    // TO THE PLAYERS
    //------------------------------------------------------------------------------------------------------------------

    @Override
    public void sendEventToView(EventClient event) {
        players.get(event.getPlayerId()).receive(event);
    }

    @Override
    public void gameEnded() {
        // the views already say it
    }

    private void showAll() {
        for (int i = 0; i < seats.length; i++)
            if (seats[i] != null) listener.show(i, new ViewWriter(seats[i].getState(), controller != null, secondsLeft()).write());
        for (PageSeat player : players) player.getState().checkShown();
    }

    private Integer secondsLeft() {
        Duration left = timer.getTimeLeft();
        return left.isZero() ? null : (int) ((left.toMillis() + 999) / 1000);
    }
}
