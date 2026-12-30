package it.polimi.se2018.fair;

import it.polimi.se2018.controller.Controller;
import it.polimi.se2018.controller.GameListener;
import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LuckAnswer;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameProof;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LuckRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.TableCheck;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.utils.Resources;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.StateUpdater;
import it.polimi.se2018.web.ActionReader;
import it.polimi.se2018.web.ActionWriter;
import it.polimi.se2018.web.JsonWriter;
import it.polimi.se2018.web.SeededRandom;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Who hosts runs the game, so he could cheat with another program. A witness is next to each player: it follows the
 * game on its own, keeps the table of each round and the moves of the player, and at the end plays everything again.
 */
public class GameWitness extends StateUpdater {
    static final String PROGRAM = "program";
    static final String VERSION = version();

    private static final Logger LOGGER = Logger.getLogger(GameWitness.class.getName());
    private static final int MAX_ENTRIES = 20_000;
    private static final int LAST_CHECK = GameBoard.ROUNDS;
    private static final int CODE_LENGTH = 6;
    private static final String CODE_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final Consumer<EventServer> server;
    private final Consumer<Verdict> onVerdict;
    private final Executor executor;

    private String commit = "";
    private String number = "";
    private boolean justEntered;
    private boolean askedTwice;
    private List<String> moves = new ArrayList<>();
    private Map<Integer, String> tables = new TreeMap<>();

    private static class Mismatch extends Exception {
        Mismatch(String message) {
            super(message);
        }
    }

    /**
     * @param server    where to send the number of the player.
     * @param onVerdict called in another thread, because playing the game again takes a while.
     */
    public GameWitness(Consumer<EventServer> server, Consumer<Verdict> onVerdict) {
        this(server, onVerdict, task -> Thread.ofVirtual().name("Witness").start(task));
    }

    GameWitness(Consumer<EventServer> server, Consumer<Verdict> onVerdict, Executor executor) {
        this.server = server;
        this.onVerdict = onVerdict;
        this.executor = executor;
    }

    /**
     * The same game goes on the web page too, and there it is another program: they agree if this file is the same.
     */
    private static String version() {
        try (InputStream game = Resources.open("web/game/vetrata.wasm")) {
            return HexFormat.of().formatHex(Luck.digest(game.readAllBytes()));
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
    }

    /**
     * To be called with every event of the server, in order.
     */
    public void receive(EventClient event) {
        event.acceptGeneric(this);
    }

    /**
     * To be called with every move of the player.
     */
    public void sent(EventController event) {
        try {
            moves.add(moveText(event));
        } catch (IllegalArgumentException ex) {
            LOGGER.log(Level.FINE, "Not a move", ex);
        }
    }

    /**
     * Without the number of the turn, that is added later by who sends the move.
     */
    private static String moveText(EventController event) {
        Map<String, Object> move = ActionWriter.write(event);
        move.remove("turnId");
        return JsonWriter.write(move);
    }

    /**
     * The state starts again, also for who comes back in the same game: what happened until then is kept.
     */
    @Override
    public void visit(LoginResponse event) {
        if (!event.isLoginSuccessFull()) return;
        state = new GameState();
        justEntered = true;
    }

    @Override
    public void visit(LuckRequest event) {
        if (!event.getCommit().equals(commit)) {
            // to ask again with another secret, for the same game, is a way to choose the dice
            askedTwice = !justEntered;
            justEntered = false;
            commit = event.getCommit();
            number = Luck.newNumber();
            moves = new ArrayList<>();
            tables = new TreeMap<>();
        }
        server.accept(new LuckAnswer(number));
    }

    @Override
    public void visit(TableCheck event) {
        super.visit(event);
        tables.put(event.getRound(), state.tableText());
    }

    @Override
    public void visit(GameProof event) {
        Memory memory = new Memory(state.getMe(), commit, number, askedTwice, List.copyOf(moves), new TreeMap<>(tables));
        executor.execute(() -> onVerdict.accept(check(event.getJson(), memory)));
    }

    /**
     * @return the table of each round, as this player saw it.
     */
    Map<Integer, String> getTables() {
        return tables;
    }

    /**
     * What this player knows of the game.
     */
    private record Memory(int me, String commit, String number, boolean askedTwice, List<String> moves, Map<Integer, String> tables) {
    }

    private static Verdict check(String json, Memory memory) {
        try {
            if (!(new JSONParser().parse(json) instanceof Map<?, ?> proof)) throw new Mismatch("I dati della partita sono incompleti.");
            if (memory.commit.isEmpty()) return Verdict.unknown("Sei rientrato con un altro programma, che non ha seguito la partita dall'inizio.");
            if (!VERSION.equals(proof.get("version"))) return Verdict.unknown("Chi ospita ha una versione diversa del gioco.");
            return check(proof, memory);
        } catch (Mismatch ex) {
            return Verdict.wrong(ex.getMessage());
        } catch (ParseException | RuntimeException ex) {
            LOGGER.log(Level.WARNING, "The game can't be played again", ex);
            return Verdict.wrong("I dati della partita non si possono rigiocare.");
        }
    }

    private static Verdict check(Map<?, ?> proof, Memory memory) throws Mismatch {
        String secret = (String) proof.get("secret");
        List<String> numbers = ((List<?>) proof.get("luck")).stream().map(String.class::cast).toList();
        List<?> log = (List<?>) proof.get("log");
        if (!Luck.isNumber(secret) || log.size() > MAX_ENTRIES) throw new Mismatch("I dati della partita sono incompleti.");
        if (memory.askedTwice) throw new Mismatch("Chi ospita ha preparato i dadi più di una volta.");
        if (!Luck.commitTo(secret).equals(memory.commit)) throw new Mismatch("Chi ospita ha cambiato il numero che decide i dadi.");
        String mine = numbers.get(memory.me);
        if (mine.isEmpty()) return Verdict.unknown("Il numero del tuo dispositivo non è arrivato in tempo, quindi non ha contato per i dadi.");
        if (!mine.equals(memory.number)) throw new Mismatch("I dadi non dipendono dal numero scelto dal tuo dispositivo.");
        checkMine(log, memory);
        Map<Integer, String> again = new Replay(log, Luck.seed(secret, numbers), (List<?>) proof.get("times"), memory.me).tables();
        for (Map.Entry<Integer, String> table : memory.tables.entrySet()) {
            if (table.getValue().equals(again.get(table.getKey()))) continue;
            throw new Mismatch(table.getKey() == LAST_CHECK ? "La fine della partita è diversa da quella che hai visto."
                    : "Il tavolo che hai visto all'inizio del round " + (table.getKey() + 1) + " non segue le regole del gioco.");
        }
        return Verdict.fair(codeOf(secret, numbers, log));
    }

    /**
     * A move can be lost with the connection, but none can appear that the player did not make.
     */
    private static void checkMine(List<?> log, Memory memory) throws Mismatch {
        int next = 0;
        for (Object line : log) {
            List<?> entry = (List<?>) line;
            if (!"action".equals(entry.get(1)) || !Long.valueOf(memory.me).equals(entry.get(2))) continue;
            String move = moveText(ActionReader.readParsed(entry.get(3)));
            while (next < memory.moves.size() && !memory.moves.get(next).equals(move)) next++;
            if (next++ >= memory.moves.size()) throw new Mismatch("Fra le tue mosse ce n'è una che non hai fatto.");
        }
    }

    private static String codeOf(String secret, List<String> numbers, List<?> log) {
        byte[] hash = Luck.digest(JsonWriter.write(List.of(secret, numbers, codeLog(log))).getBytes(StandardCharsets.UTF_8));
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) code.append(CODE_LETTERS.charAt((hash[i] & 0xff) % CODE_LETTERS.length()));
        return code.toString();
    }

    /**
     * The parser forgets the order of the fields of a move, the page does not.
     */
    private static List<List<Object>> codeLog(List<?> log) {
        return log.stream().map(line -> {
            List<Object> entry = new ArrayList<>((List<?>) line);
            if ("action".equals(entry.get(1))) entry.set(3, ActionWriter.write(ActionReader.readParsed(entry.get(3))));
            return entry;
        }).toList();
    }

    /**
     * The game played again from what was written.
     */
    private static class Replay extends StateUpdater implements GameListener {
        private final Map<Integer, String> tables = new TreeMap<>();
        private final GameTime time = new GameTime(() -> {
        });
        private final int me;

        Replay(List<?> log, String seed, List<?> times, int me) throws Mismatch {
            this.me = me;
            String[] names = log.stream().map(line -> (List<?>) line).filter(entry -> "join".equals(entry.get(1)))
                    .map(entry -> (String) entry.get(2)).toArray(String[]::new);
            Controller controller = new Controller(names, this, time, new GameTimes(Duration.ofMillis((Long) times.getFirst()),
                    Duration.ofMillis((Long) times.getLast())), new SeededRandom(seed), List.of());
            for (Object line : log) play(controller, (List<?>) line);
        }

        private void play(Controller controller, List<?> entry) throws Mismatch {
            long now = (Long) entry.getFirst();
            String what = (String) entry.get(1);
            if (now < time.now()) throw new Mismatch("L'elenco delle mosse non è in ordine.");
            if ("time".equals(what)) {
                if (!time.isOver(now)) throw new Mismatch("Il tempo di un turno è scaduto prima del dovuto.");
                time.goTo(now);
                time.expire();
                return;
            }
            if (time.isOver(now)) throw new Mismatch("Un giocatore ha avuto più tempo del dovuto.");
            time.goTo(now);
            switch (what) {
                case "join" -> {
                    // already counted
                }
                case "start" -> controller.startController();
                case "action" -> {
                    EventController event = ActionReader.readParsed(entry.get(3));
                    event.setPlayerId(((Long) entry.get(2)).intValue());
                    try {
                        controller.sendEventToController(event);
                    } catch (RuntimeException ex) {
                        LOGGER.log(Level.FINE, "Refused also the first time", ex);
                    }
                }
                case "down" -> controller.playerDown(((Long) entry.get(2)).intValue());
                case "up" -> controller.playerUp(((Long) entry.get(2)).intValue());
                default -> throw new Mismatch("L'elenco delle mosse contiene qualcosa di sconosciuto.");
            }
        }

        @Override
        public void sendEventToView(EventClient event) {
            if (event.getPlayerId() == me) event.acceptGeneric(this);
        }

        @Override
        public void gameEnded() {
            // the last table says it
        }

        @Override
        public void visit(TableCheck event) {
            super.visit(event);
            tables.put(event.getRound(), state.tableText());
        }

        Map<Integer, String> tables() {
            return tables;
        }
    }
}
