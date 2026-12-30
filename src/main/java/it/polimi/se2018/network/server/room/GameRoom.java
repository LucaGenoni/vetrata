package it.polimi.se2018.network.server.room;

import it.polimi.se2018.controller.GameListener;
import it.polimi.se2018.fair.GameRecorder;
import it.polimi.se2018.fair.Luck;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.Countdown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameProof;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LuckRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionSetUp;
import it.polimi.se2018.model.card.window_pattern_card.CustomWindows;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.network.server.PrincipalServer;
import it.polimi.se2018.network.server.RemotePlayer;
import it.polimi.se2018.utils.ThreadTimer;
import it.polimi.se2018.utils.Timer;

import java.time.Duration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Collects the players of a game, then links them with the controller of the game.
 * The controller calls the methods of {@link GameListener} while it holds its own lock, so they take no other lock.
 *
 * @author Luca Genoni
 */
public class GameRoom implements GameListener {
    private static final Logger LOGGER = Logger.getLogger(GameRoom.class.getName());

    private static final Duration NUMBERS_TIME = Duration.ofSeconds(2);

    private final int id;
    private final PrincipalServer server;
    private final RoomSettings settings;
    private final Timer startTimer = new ThreadTimer();
    // when the game starts the position becomes the id of the player in the game
    private final List<RemotePlayer> players = new CopyOnWriteArrayList<>();
    private final Set<RemotePlayer> absents = new HashSet<>();
    private final List<WindowPatternCard> customWindows = new CustomWindows().loadCards();
    // decided before anybody enters, see Luck
    private final String secret = Luck.newNumber();
    private final Map<RemotePlayer, String> numbers = new HashMap<>();
    private boolean waitingForNumbers;
    private volatile GameRecorder game;
    private volatile boolean over;

    public GameRoom(int id, PrincipalServer server, RoomSettings settings) {
        this.id = id;
        this.server = server;
        this.settings = settings;
    }

    public int getId() {
        return id;
    }

    public List<RemotePlayer> getPlayers() {
        return List.copyOf(players);
    }

    public boolean isStarted() {
        return game != null;
    }

    public boolean isOver() {
        return over;
    }

    //------------------------------------------------------------------------------------------------------------------
    // PLAYERS
    //------------------------------------------------------------------------------------------------------------------

    /**
     * @return false if the game is already started.
     */
    public synchronized boolean addRemotePlayer(RemotePlayer player) {
        if (isStarted() || waitingForNumbers) return false;
        for (RemotePlayer present : players)
            player.sendEventToView(new UpdatePlayerConnectionSetUp(present.getNickname(), true));
        players.add(player);
        player.setRoom(this);
        if (customWindows.isEmpty()) player.sendEventToView(new LuckRequest(GameRecorder.commitTo(secret)));
        sendToAll(() -> new UpdatePlayerConnectionSetUp(player.getNickname(), true));
        if (players.size() >= settings.maxPlayers()) startGame();
        else {
            if (players.size() >= RoomSettings.MIN_PLAYERS) startTimer.start(settings.toStart(), this::startGame);
            showCountdown();
        }
        return true;
    }

    /**
     * Only the first player of the room decides, as who opens a room from a page.
     */
    public synchronized void startNow(RemotePlayer player) {
        if (players.indexOf(player) == 0) startGame();
    }

    /**
     * Waits a little for the numbers of who has just entered.
     */
    private synchronized void startGame() {
        if (isStarted() || waitingForNumbers || players.size() < RoomSettings.MIN_PLAYERS) return;
        waitingForNumbers = true;
        startTimer.start(NUMBERS_TIME, this::beginGame);
        beginIfReady();
    }

    public synchronized void addNumber(RemotePlayer player, String number) {
        if (isStarted() || !players.contains(player) || !Luck.isNumber(number)) return;
        numbers.put(player, number);
        beginIfReady();
    }

    private void beginIfReady() {
        if (waitingForNumbers && (!customWindows.isEmpty() || numbers.keySet().containsAll(players))) beginGame();
    }

    private synchronized void beginGame() {
        if (isStarted() || !waitingForNumbers) return;
        waitingForNumbers = false;
        startTimer.stop();
        String[] names = players.stream().map(RemotePlayer::getNickname).toArray(String[]::new);
        List<String> luck = players.stream().map(player -> numbers.getOrDefault(player, "")).toList();
        game = new GameRecorder(names, this, settings.game(), secret, luck, customWindows, proof -> sendToAll(() -> new GameProof(proof)));
        game.start();
        LOGGER.log(Level.INFO, "The game of the room {0} starts with {1} players", new Object[]{id, names.length});
    }

    /**
     * @return true if the place is kept for the return of the player, false if the player left the room.
     */
    public synchronized boolean playerDown(RemotePlayer player) {
        int index = players.indexOf(player);
        if (index < 0) return false;
        if (!isStarted()) {
            players.remove(index);
            numbers.remove(player);
            if (players.size() < RoomSettings.MIN_PLAYERS) {
                startTimer.stop();
                waitingForNumbers = false;
            } else beginIfReady();
            sendToAll(() -> new UpdatePlayerConnectionSetUp(player.getNickname(), false));
            showCountdown();
            return false;
        }
        if (!over && absents.add(player)) {
            sendToAll(() -> new UpdatePlayerConnectionDuringGame(player.getNickname(), false));
            game.playerDown(index);
        }
        return true;
    }

    /**
     * Gives the place of a disconnected player to the new connection.
     */
    public synchronized void reLogin(RemotePlayer previous, RemotePlayer player) {
        int index = players.indexOf(previous);
        sendToAll(() -> new UpdatePlayerConnectionDuringGame(player.getNickname(), true));
        absents.remove(previous);
        player.setRoom(this);
        players.set(index, player);
        for (RemotePlayer absent : absents) {
            EventClient event = new UpdatePlayerConnectionDuringGame(absent.getNickname(), false);
            event.setPlayerId(index);
            sendEventToView(event);
        }
        game.playerUp(index);
    }

    private void showCountdown() {
        sendToAll(() -> new Countdown(startTimer.getTimeLeft()));
    }

    private void sendToAll(Supplier<EventClient> newEvent) {
        for (int i = 0; i < players.size(); i++) {
            EventClient event = newEvent.get();
            event.setPlayerId(i);
            sendEventToView(event);
        }
    }

    //------------------------------------------------------------------------------------------------------------------
    // EVENTS OF THE GAME
    //------------------------------------------------------------------------------------------------------------------

    /**
     * Who plays is decided by the connection, not by the id written in the event.
     */
    public void sendEventToGameRoom(RemotePlayer sender, EventController event) {
        int index = players.indexOf(sender);
        GameRecorder current = game;
        if (current == null || over || index < 0) return;
        event.setPlayerId(index);
        event.setIdGame(id);
        try {
            current.action(index, event);
        } catch (RuntimeException ex) {
            // a wrong event must not close the connection of the player
            LOGGER.log(Level.WARNING, ex, () -> "Event refused: " + event.getClass().getSimpleName());
        }
    }

    @Override
    public void sendEventToView(EventClient event) {
        event.setIdGame(id);
        players.get(event.getPlayerId()).sendEventToView(event);
    }

    @Override
    public void gameEnded() {
        over = true;
        LOGGER.log(Level.INFO, "The game of the room {0} is over", id);
        Thread.startVirtualThread(() -> server.endGame(this));
    }
}
