package it.polimi.se2018.fair;

import it.polimi.se2018.controller.Controller;
import it.polimi.se2018.controller.GameListener;
import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.utils.ThreadTimer;
import it.polimi.se2018.utils.Timer;
import it.polimi.se2018.web.ActionReader;
import it.polimi.se2018.web.ActionWriter;
import it.polimi.se2018.web.JsonWriter;
import it.polimi.se2018.web.SeededRandom;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.LongSupplier;

/**
 * Runs a game and writes down all that enters it, with its time, so that at the end everybody can play it again.
 * What happens can come from any thread: here it is put in order, before the lock of the controller.
 */
public class GameRecorder implements GameListener {
    /** Of a player in a game, that needs a few hundreds: the list is kept until the end. */
    static final int MAX_MOVES = 3000;

    private final GameListener listener;
    private final Consumer<String> onProof;
    private final GameTimes times;
    private final String secret;
    private final List<String> numbers;
    private final LongSupplier clock;
    private final Timer alarm;
    private final long begin;
    private final GameTime time = new GameTime(this::setAlarm);
    private final List<List<Object>> log = new ArrayList<>();
    private final boolean[] online;
    private final int[] moves;
    private final Controller controller;
    private boolean ended;
    private boolean told;

    /**
     * @param numbers       the one of each player, empty where there is none.
     * @param customWindows with them the others can't play the game again, so there is no proof.
     * @param onProof       receives the proof when the game is over.
     */
    public GameRecorder(String[] names, GameListener listener, GameTimes times, String secret, List<String> numbers,
                        List<WindowPatternCard> customWindows, Consumer<String> onProof) {
        this(names, listener, times, secret, numbers, customWindows, onProof, () -> System.nanoTime() / 1_000_000, new ThreadTimer());
    }

    GameRecorder(String[] names, GameListener listener, GameTimes times, String secret, List<String> numbers,
                 List<WindowPatternCard> customWindows, Consumer<String> onProof, LongSupplier clock, Timer alarm) {
        this.listener = listener;
        this.times = times;
        this.secret = secret;
        this.numbers = List.copyOf(numbers);
        this.onProof = customWindows.isEmpty() ? onProof : _ -> {
        };
        this.clock = clock;
        this.alarm = alarm;
        begin = clock.getAsLong();
        online = new boolean[names.length];
        moves = new int[names.length];
        Arrays.fill(online, true);
        for (String name : names) log.add(List.of(0L, "join", name));
        controller = new Controller(names, this, time, times, new SeededRandom(Luck.seed(secret, numbers)), customWindows);
    }

    public synchronized void start() {
        enter(controller::startController, "start");
    }

    /**
     * A move that could not be written is not a move of the game, and after too many no other one is.
     */
    public synchronized void action(int player, EventController event) {
        Map<String, Object> action;
        try {
            action = ActionWriter.write(event);
        } catch (IllegalArgumentException _) {
            return;
        }
        if (!online[player] || moves[player] >= MAX_MOVES) return;
        moves[player]++;
        EventController copy = ActionReader.readParsed(action);
        copy.setPlayerId(player);
        enter(() -> controller.sendEventToController(copy), "action", (long) player, action);
    }

    public synchronized void playerDown(int player) {
        if (!online[player]) return;
        online[player] = false;
        enter(() -> controller.playerDown(player), "down", (long) player);
    }

    public synchronized void playerUp(int player) {
        online[player] = true;
        enter(() -> controller.playerUp(player), "up", (long) player);
    }

    private void enter(Runnable happening, Object... entry) {
        long now = Math.max(time.now(), clock.getAsLong() - begin);
        // the alarm can be late, for a computer that slept
        while (!ended && time.isOver(now)) expire(now);
        if (ended) return;
        write(now, entry);
        try {
            happening.run();
        } finally {
            tellIfOver();
        }
    }

    private void expire(long now) {
        write(now, "time");
        time.expire();
        tellIfOver();
    }

    private void write(long now, Object... entry) {
        time.goTo(now);
        List<Object> line = new ArrayList<>(List.of(now));
        line.addAll(Arrays.asList(entry));
        log.add(line);
    }

    /**
     * The true countdown follows the one of the game.
     */
    private void setAlarm() {
        if (time.isRunning()) alarm.start(Duration.ofMillis(time.getDue() - time.now()), this::ring);
        else alarm.stop();
    }

    private synchronized void ring() {
        long now = Math.max(time.now(), clock.getAsLong() - begin);
        if (ended || !time.isRunning()) return;
        if (time.isOver(now)) expire(now);
        else alarm.start(Duration.ofMillis(time.getDue() - now), this::ring); // too early, or for a countdown of before
    }

    @Override
    public void sendEventToView(EventClient event) {
        listener.sendEventToView(event);
    }

    @Override
    public void gameEnded() {
        ended = true;
        listener.gameEnded();
    }

    private void tellIfOver() {
        if (!ended || told) return;
        told = true;
        onProof.accept(proof());
    }

    private String proof() {
        Map<String, Object> proof = new LinkedHashMap<>();
        proof.put("version", GameWitness.VERSION);
        proof.put("by", GameWitness.PROGRAM);
        proof.put("times", List.of(times.turn().toMillis(), times.comeBack().toMillis()));
        proof.put("secret", secret);
        proof.put("luck", numbers);
        proof.put("log", log);
        return JsonWriter.write(proof);
    }

    public static String commitTo(String secret) {
        return Luck.commitTo(secret);
    }
}
