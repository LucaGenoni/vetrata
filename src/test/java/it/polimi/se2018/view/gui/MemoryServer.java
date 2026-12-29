package it.polimi.se2018.view.gui;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.controller.Controller;
import it.polimi.se2018.controller.GameListener;
import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.UpdaterView;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.utils.Timer;
import it.polimi.se2018.view.UIInterface;

import java.time.Duration;
import java.io.*;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.stream.LongStream;

/**
 * A server without network, that runs a true {@link Controller}. As on the network, the players get copies of the
 * events. The time of a turn ends only when {@link #expireTurn()} is called.
 */
class MemoryServer implements GameListener, Timer {

    static final String TAKEN_NAME = "occupato";

    private final List<MemoryClient> clients = new CopyOnWriteArrayList<>();
    private final Map<String, Integer> seats = new ConcurrentHashMap<>();
    private volatile Controller controller;
    private volatile Runnable turnEnd;
    private volatile Duration timeLeft = Duration.ZERO;

    AbstractClient createClient(UIInterface view, String ip, int port, int rmi0socket1) {
        return new MemoryClient(view);
    }

    void startGame(long seed, String... names) {
        controller = new Controller(names, this, this, new GameTimes(Duration.ofSeconds(90), Duration.ofSeconds(60)), new Random(seed), List.of());
        controller.startController();
    }

    /**
     * @return the seed of a game for two players with this tool card on the table.
     */
    static long seedWith(String toolCard) {
        return LongStream.iterate(0, seed -> seed + 1).filter(seed -> {
            GameBoard board = new GameBoard(new String[]{"a", "b"}, new Random(seed), List.of());
            board.startGame(new UpdaterView(board, new Nobody()));
            return Arrays.stream(board.getToolCard()).anyMatch(card -> card.getName().equals(toolCard));
        }).findFirst().orElseThrow();
    }

    private static class Nobody implements GameListener {

        @Override
        public void sendEventToView(EventClient event) {
            //nobody is playing
        }

        @Override
        public void gameEnded() {
            //nobody is playing
        }
    }

    void expireTurn() {
        turnEnd.run();
    }

    /**
     * Delivers an event that no controller has sent.
     */
    void deliver(int player, EventClient event) {
        event.setPlayerId(player);
        sendEventToView(event);
    }

    boolean isConnected(int player) {
        return !clients.get(player).isDown();
    }

    /**
     * The connection falls, and the game knows it.
     */
    void dropConnection(int player) {
        clients.get(player).dropped.countDown();
        if (controller == null) return;
        tellEveryone(player, false);
        controller.playerDown(player);
    }

    private void tellEveryone(int seat, boolean connected) {
        String name = seats.entrySet().stream().filter(entry -> entry.getValue() == seat).findFirst().orElseThrow().getKey();
        for (int i = 0; i < clients.size(); i++) deliver(i, new UpdatePlayerConnectionDuringGame(name, connected));
    }

    /**
     * Ends the threads of the clients.
     */
    void close() {
        clients.forEach(client -> client.dropped.countDown());
    }

    @Override
    public void sendEventToView(EventClient event) {
        clients.get(event.getPlayerId()).sendEventToUIInterface(copy(event));
    }

    @Override
    public void gameEnded() {
        turnEnd = null;
    }

    @Override
    public void start(Duration length, Runnable task) {
        timeLeft = length;
        turnEnd = task;
    }

    @Override
    public Duration getTimeLeft() {
        return timeLeft;
    }

    @Override
    public void stop() {
        turnEnd = null;
    }

    private static EventClient copy(EventClient event) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (ObjectOutputStream out = new ObjectOutputStream(bytes)) {
                out.writeObject(event);
            }
            try (ObjectInputStream in = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
                return (EventClient) in.readObject();
            }
        } catch (IOException | ClassNotFoundException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * A true client, where the network is replaced by calls to this server.
     */
    private class MemoryClient extends AbstractClient {

        private final CountDownLatch dropped = new CountDownLatch(1);

        MemoryClient(UIInterface view) {
            super("memory", 0, view);
        }

        @Override
        protected void openConnection() {
            //always there
        }

        @Override
        protected void listen() throws IOException, InterruptedException {
            dropped.await();
            throw new IOException("Dropped by the test");
        }

        @Override
        protected void deliver(EventServer event) {
            if (event instanceof LoginRequest request) login(request);
            else controller.sendEventToController((EventController) event);
        }

        private void login(LoginRequest request) {
            boolean accepted = !request.getNickname().equals(TAKEN_NAME);
            LoginResponse response = new LoginResponse(accepted, "Questo nome è già di un altro giocatore", true);
            response.setNickname(request.getNickname());
            sendEventToUIInterface(response);
            if (accepted) takeSeat(request.getNickname());
        }

        /**
         * Who comes back finds their seat again.
         */
        private void takeSeat(String nickname) {
            Integer seat = seats.putIfAbsent(nickname, clients.size());
            if (seat == null) clients.add(this);
            else {
                clients.set(seat, this);
                tellEveryone(seat, true);
                controller.playerUp(seat);
            }
        }

        @Override
        protected void closeConnection() {
            //nothing to free
        }
    }
}
