package it.polimi.se2018.fair;

import it.polimi.se2018.controller.GameListener;
import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LuckAnswer;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameProof;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LuckRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdateSinglePlayerToken;
import it.polimi.se2018.utils.Timer;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import it.polimi.se2018.web.JsonWriter;
import org.json.simple.parser.JSONParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.function.Consumer;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Whole games of the program, with players that move by chance, checked at the end by a witness for each player.
 */
class GameWitnessTest {
    private static final GameTimes TIMES = new GameTimes(Duration.ofSeconds(90), Duration.ofSeconds(60));

    /** The clock of the computer, moved by hand. */
    private static class ManualTimer implements Timer {
        private long now;
        private long due;
        private Runnable task;

        @Override
        public void start(Duration length, Runnable newTask) {
            due = now + length.toMillis();
            task = newTask;
        }

        @Override
        public void stop() {
            task = null;
        }

        @Override
        public Duration getTimeLeft() {
            throw new UnsupportedOperationException();
        }

        void advance(long milliseconds) {
            now += milliseconds;
            if (task == null || due > now) return;
            Runnable expired = task;
            task = null;
            expired.run();
        }
    }

    private static class Table implements GameListener {
        final List<GameWitness> witnesses = new ArrayList<>();
        final List<Verdict> verdicts = new ArrayList<>();
        final List<String> numbers = new ArrayList<>();
        final ManualTimer timer = new ManualTimer();
        final Random random;
        final boolean[] online;
        final String secret = Luck.newNumber();
        GameRecorder game;
        String proof;
        // changes what the players receive, as a server that cheats
        Consumer<EventClient> cheat = _ -> {
        };

        Table(long seed) {
            random = new Random(seed);
            int players = 2 + (int) (seed % 3);
            online = new boolean[players];
            Arrays.fill(online, true);
            for (int i = 0; i < players; i++) {
                GameWitness witness = new GameWitness(answer -> numbers.add(((LuckAnswer) answer).getNumber()), verdicts::add, Runnable::run);
                witnesses.add(witness);
                witness.receive(new LoginResponse(true, "", true));
                witness.receive(new LuckRequest(Luck.commitTo(secret)));
            }
        }

        Table play() {
            String[] names = IntStream.range(0, online.length).mapToObj(i -> "Giocatore " + i).toArray(String[]::new);
            game = new GameRecorder(names, this, TIMES, secret, numbers, List.of(), told -> proof = told, () -> timer.now, timer);
            game.start();
            for (int steps = 0; proof == null; steps++) {
                assertTrue(steps < 20_000, "The game never ends");
                step();
            }
            return this;
        }

        private void step() {
            int player = random.nextInt(online.length);
            timer.advance(random.nextInt(3000));
            double choice = random.nextDouble();
            if (proof != null) return;
            if (choice < 0.004 && IntStream.range(0, online.length).filter(i -> online[i]).count() > 1) {
                online[player] = false;
                game.playerDown(player);
            } else if (!online[player]) {
                if (choice > 0.3) return;
                online[player] = true;
                game.playerUp(player);
            } else if (choice < 0.01) timer.advance(100_000);
            else if (choice < 0.015) move(player, new ControllerBreak(true));
            else if (choice < 0.03) move(player, new ControllerBreak(false));
            else {
                EventController event = choose(witnesses.get(player).getState());
                if (event != null) move(player, event);
            }
        }

        void move(int player, EventController event) {
            event.setTurn(witnesses.get(player).getState().getTurnId());
            witnesses.get(player).sent(event);
            game.action(player, event);
        }

        private EventController choose(GameState state) {
            return switch (state.getRequest()) {
                case NONE -> null;
                case WINDOW -> {
                    ControllerSelectInitialWindowPatternCard event = new ControllerSelectInitialWindowPatternCard();
                    event.setSelectedIndex(random.nextInt(4));
                    yield event;
                }
                case MOVE -> {
                    int die = random.nextInt(state.getDraftPool().size() + 2);
                    if (die < state.getDraftPool().size()) yield new ControllerMoveDrawAndPlaceDie(die);
                    if (die == state.getDraftPool().size()) yield new ControllerEndTurn();
                    ControllerSelectToolCard event = new ControllerSelectToolCard();
                    event.setIndexToolCard(random.nextInt(3));
                    yield event;
                }
                default -> {
                    double choice = random.nextDouble();
                    if (choice < 0.05) yield new ControllerUndoDiceInsert();
                    if (choice < 0.08) yield new ControllerEnough();
                    if (choice < 0.12) yield new ControllerEndTurn();
                    ControllerInfoEffect event = new ControllerInfoEffect();
                    boolean isPlace = state.getRequest() == Request.CELL || state.getRequest() == Request.TRACK_DIE;
                    event.setInfo(isPlace ? new int[]{random.nextInt(4), random.nextInt(5)} : new int[]{random.nextInt(6)});
                    yield event;
                }
            };
        }

        @Override
        public void sendEventToView(EventClient event) {
            if (!online[event.getPlayerId()]) return;
            cheat.accept(event);
            witnesses.get(event.getPlayerId()).receive(event);
        }

        @Override
        public void gameEnded() {
            // the proof says it
        }

        List<Verdict> judge(String told) {
            verdicts.clear();
            witnesses.forEach(witness -> witness.receive(new GameProof(told)));
            return List.copyOf(verdicts);
        }
    }

    @ParameterizedTest
    @ValueSource(longs = {1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20})
    void aFairGameIsVerifiedByEverybody(long seed) throws IOException {
        Table table = new Table(seed).play();
        List<Verdict> verdicts = table.judge(table.proof);
        assertEquals(table.witnesses.size(), verdicts.size());
        for (Verdict verdict : verdicts) assertEquals(verdicts.getFirst(), verdict);
        assertEquals(Verdict.Result.FAIR, verdicts.getFirst().result(), verdicts.getFirst().reason());
        // scripts/fair-test.mjs checks the same games with the program of the web page
        Path folder = Files.createDirectories(Path.of("target", "proofs"));
        Files.writeString(folder.resolve(seed + ".json"), JsonWriter.write(Map.of("proof", table.proof, "commit", Luck.commitTo(table.secret),
                "numbers", table.numbers, "code", verdicts.getFirst().code(), "tables", table.witnesses.getFirst().getTables().entrySet().stream().collect(Collectors.toMap(line -> line.getKey().toString(), Map.Entry::getValue)))));
    }

    private static void assertFound(String reason, Verdict verdict) {
        assertEquals(Verdict.Result.WRONG, verdict.result());
        assertTrue(verdict.reason().contains(reason), verdict.reason());
    }

    /** @return the proof with a change, told to the first player. */
    @SuppressWarnings("unchecked")
    private static Verdict judge(Table table, Consumer<Map<String, Object>> change) throws Exception {
        Map<String, Object> proof = (Map<String, Object>) new JSONParser().parse(table.proof);
        change.accept(proof);
        return table.judge(JsonWriter.write(proof)).getFirst();
    }

    @SuppressWarnings("unchecked")
    private static List<List<Object>> log(Map<String, Object> proof) {
        return (List<List<Object>>) proof.get("log");
    }

    @Test
    @SuppressWarnings("unchecked")
    void aChangedProofIsFoundOut() throws Exception {
        Table table = new Table(2).play();
        assertEquals(Verdict.Result.FAIR, judge(table, _ -> {
        }).result());
        assertFound("cambiato il numero", judge(table, proof -> proof.put("secret", Luck.newNumber())));
        assertFound("non dipendono", judge(table, proof -> ((List<Object>) proof.get("luck")).set(0, Luck.newNumber())));
        assertEquals(Verdict.Result.UNKNOWN, judge(table, proof -> ((List<Object>) proof.get("luck")).set(0, "")).result());
        assertEquals(Verdict.Result.UNKNOWN, judge(table, proof -> proof.put("version", "other")).result());
        assertEquals(Verdict.Result.WRONG, judge(table, proof -> ((List<Object>) proof.get("luck")).set(1, Luck.newNumber())).result());
        assertFound("non hai fatto", judge(table, proof -> log(proof).add(List.of(log(proof).getLast().getFirst(), "action", 0L, Map.of("type", "tool", "turnId", 999L)))));
        assertFound("sconosciuto", judge(table, proof -> log(proof).add(List.of(log(proof).getLast().getFirst(), "dice"))));
        assertFound("ordine", judge(table, proof -> log(proof).getLast().set(0, 0L)));
        assertFound("prima del dovuto", judge(table, proof -> log(proof).add(table.online.length + 1, new ArrayList<>(List.of(0L, "time")))));
        assertEquals(Verdict.Result.WRONG, judge(table, proof -> proof.put("log", log(proof).subList(0, log(proof).size() / 2))).result());
        assertEquals(Verdict.Result.WRONG, judge(table, proof -> proof.remove("log")).result());
        assertEquals(Verdict.Result.WRONG, table.judge("not json").getFirst().result());
    }

    @Test
    void whoSeesAnotherTableFindsItOut() {
        Table table = new Table(3);
        boolean[] cheated = {false};
        table.cheat = event -> {
            if (event.getPlayerId() != 0 || !(event instanceof UpdateSinglePlayerToken)) return;
            if (table.witnesses.getFirst().getState().getRound() < 3) return;
            cheated[0] = true;
            table.witnesses.getFirst().getState().visit(new UpdateSinglePlayerToken(1, 9));
        };
        table.play();
        if (cheated[0]) assertEquals(Verdict.Result.WRONG, table.judge(table.proof).getFirst().result());
        assertEquals(Verdict.Result.FAIR, table.judge(table.proof).get(1).result());
    }

    @Test
    void theDiceCannotBePreparedTwice() throws Exception {
        Table table = new Table(2).play();
        GameWitness witness = table.witnesses.getFirst();
        witness.receive(new LuckRequest("another"));
        witness.receive(new LuckRequest(Luck.commitTo(table.secret)));
        assertFound("più di una volta", table.judge(table.proof).getFirst());
    }

    @Test
    void whoComesFromAnotherProgramCannotSay() {
        Table table = new Table(2).play();
        List<Verdict> verdicts = new ArrayList<>();
        GameWitness late = new GameWitness(_ -> fail("Nobody asked"), verdicts::add, Runnable::run);
        late.receive(new LoginResponse(true, "", false));
        late.receive(new GameProof(table.proof));
        assertEquals(Verdict.Result.UNKNOWN, verdicts.getFirst().result());
    }
}
