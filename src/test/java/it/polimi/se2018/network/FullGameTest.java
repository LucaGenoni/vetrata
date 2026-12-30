package it.polimi.se2018.network;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.fair.GameWitness;
import it.polimi.se2018.fair.Verdict;
import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.AskLogin;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdateStatPodium;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.network.client.ClientFactory;
import it.polimi.se2018.network.server.Server;
import it.polimi.se2018.network.server.rmi.RMIServer;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.network.server.socket.SocketServer;
import it.polimi.se2018.network.server.web.WebServer;
import it.polimi.se2018.view.UIInterface;
import it.polimi.se2018.view.gui.state.Notice;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.ServerSocket;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Whole games from the login to the podium, through sockets, RMI and the web page.
 */
class FullGameTest {
    private static final Duration NEVER = Duration.ofHours(1);
    private static final int PLAYERS = 4;

    @Test
    void twoGamesArePlayedToTheEnd() throws Exception {
        Server server = new Server(new RoomSettings(PLAYERS, NEVER, new GameTimes(NEVER, NEVER)));
        SocketServer sockets = new SocketServer(server, 0);
        server.start(sockets);
        int rmiPort = freePort();
        server.start(new RMIServer(server, "localhost", rmiPort));
        try {
            List<Bot> bots = IntStream.range(0, 2 * PLAYERS)
                    .mapToObj(i -> new Bot(i, i % 2, i % 2 == 0 ? rmiPort : sockets.getLocalPort())).toList();
            for (int game = 0; game < 2; game++) {
                int[][] first = null;
                Verdict verdict = null;
                for (Bot bot : bots.subList(game * PLAYERS, (game + 1) * PLAYERS)) {
                    int[][] podium = bot.podium.get(30, TimeUnit.SECONDS);
                    bot.ended.get(30, TimeUnit.SECONDS);
                    assertEquals(PLAYERS, podium.length);
                    if (first == null) first = podium;
                    assertArrayEquals(first, podium);
                    if (verdict == null) verdict = bot.verdict.get(30, TimeUnit.SECONDS);
                    assertEquals(verdict, bot.verdict.get(30, TimeUnit.SECONDS));
                    assertEquals(Verdict.Result.FAIR, verdict.result(), verdict.reason());
                }
            }
            bots.forEach(bot -> bot.network.shutDownClient());
        } finally {
            server.stopServer();
        }
    }

    @Test
    void theFourKindsOfClientsPlayTheSameGame() throws Exception {
        Server server = new Server(new RoomSettings(PLAYERS, NEVER, new GameTimes(NEVER, NEVER)));
        SocketServer sockets = new SocketServer(server, 0);
        WebServer web = new WebServer(server, 0, "PC", "127.0.0.1");
        server.start(sockets);
        server.start(web);
        int rmiPort = freePort();
        server.start(new RMIServer(server, "localhost", rmiPort));
        try (ExecutorService pages = Executors.newVirtualThreadPerTaskExecutor()) {
            Future<List<String>> first = pages.submit(() -> new PageBot(web.getLocalPort(), 0).play());
            Future<List<String>> second = pages.submit(() -> new PageBot(web.getLocalPort(), 1).play());
            Bot rmi = new Bot(0, 0, rmiPort);
            Bot socket = new Bot(1, 1, sockets.getLocalPort());
            int[][] podium = rmi.podium.get(60, TimeUnit.SECONDS);
            assertArrayEquals(podium, socket.podium.get(60, TimeUnit.SECONDS));
            assertEquals(Verdict.Result.FAIR, rmi.verdict.get(30, TimeUnit.SECONDS).result());
            assertEquals(rmi.verdict.get(), socket.verdict.get(30, TimeUnit.SECONDS));
            List<String> ranking = first.get(60, TimeUnit.SECONDS);
            assertEquals(ranking, second.get(60, TimeUnit.SECONDS));
            assertEquals(Arrays.stream(podium).map(FullGameTest::line).toList(), ranking);
            rmi.network.shutDownClient();
            socket.network.shutDownClient();
        } finally {
            server.stopServer();
        }
    }

    /**
     * @param row index of the player and then the points.
     */
    private static String line(int[] row) {
        return row[0] + " " + Arrays.stream(row).skip(1).boxed().toList();
    }

    private static int freePort() throws IOException {
        try (ServerSocket free = new ServerSocket(0)) {
            return free.getLocalPort();
        }
    }

    /**
     * Player that answers at random to every request.
     */
    private static class Bot implements UIInterface {
        private static final int MAX_ERRORS = 30;

        private final String name;
        private final Random random;
        private final AbstractClient network;
        private final CompletableFuture<int[][]> podium = new CompletableFuture<>();
        private final CompletableFuture<Void> ended = new CompletableFuture<>();
        private final CompletableFuture<Verdict> verdict = new CompletableFuture<>();
        private final GameWitness witness = new GameWitness(this::sendToServer, verdict::complete);
        private int moves;
        private int errors;

        Bot(int index, int protocol, int port) {
            name = "Bot" + index;
            random = new Random(index);
            network = new ClientFactory().createClient(this, "localhost", port, protocol);
            network.connectToServer();
        }

        @Override
        public void showEventView(EventClient event) {
            synchronized (witness) {
                witness.receive(event);
                assertNotEquals(Notice.Kind.WARNING, witness.getState().getNotice().kind(), "The table is another");
            }
            switch (event) {
                case AskLogin _ -> network.sendEventToController(new LoginRequest(name));
                case SelectInitialWindowPatternCard _ -> chooseWindow();
                case StartPlayerTurn _ -> {
                    moves = 0;
                    chooseMove();
                }
                case MessageOk ok when ok.isShowTurnMenu() -> chooseMove();
                case MessageError error -> {
                    errors++;
                    if (error.isShowMenuTurn()) chooseMove();
                }
                case SelectDiceFromDraftPool _ -> answer(random.nextInt(9));
                case SelectCellOfWindow _ -> answer(random.nextInt(4), random.nextInt(5));
                case SelectDiceFromRoundTrack _ -> answer(random.nextInt(10), random.nextInt(3));
                case SelectIncrementOrDecreaseDice _ -> answer(random.nextBoolean() ? 1 : -1);
                case SelectValueDice _ -> answer(random.nextInt(1, 7));
                case SelectToolCard _ -> chooseTool();
                case UpdateStatPodium result -> podium.complete(result.getSortedPlayer());
                case EndGame _ -> ended.complete(null);
                default -> {
                }
            }
        }

        private void sendToServer(EventServer event) {
            network.sendEventToController(event);
        }

        private void chooseWindow() {
            ControllerSelectInitialWindowPatternCard event = new ControllerSelectInitialWindowPatternCard();
            event.setSelectedIndex(random.nextInt(4));
            sendEventToNetwork(event);
        }

        private void chooseTool() {
            ControllerSelectToolCard event = new ControllerSelectToolCard();
            event.setIndexToolCard(random.nextInt(3));
            sendEventToNetwork(event);
        }

        private void chooseMove() {
            errors = 0;
            sendEventToNetwork(switch (moves++) {
                case 0 -> new ControllerMoveUseToolCard();
                case 1 -> new ControllerMoveDrawAndPlaceDie();
                default -> new ControllerEndTurn();
            });
        }

        private void answer(int... info) {
            if (errors > MAX_ERRORS) {
                sendEventToNetwork(new ControllerEndTurn());
                return;
            }
            ControllerInfoEffect event = new ControllerInfoEffect();
            event.setInfo(info);
            sendEventToNetwork(event);
        }

            public void sendEventToNetwork(EventController event) {
            synchronized (witness) {
                witness.sent(event);
            }
            network.sendEventToController(event);
        }
    }
}
