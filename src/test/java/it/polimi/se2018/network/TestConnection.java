package it.polimi.se2018.network;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.ServerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.ControllerSelectInitialWindowPatternCard;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.AskLogin;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.ConnectionDown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageOk;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.StartGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.UpdateNamePlayers;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.network.client.ClientFactory;
import it.polimi.se2018.network.client.rmi.RMIClientInterface;
import it.polimi.se2018.network.server.Server;
import it.polimi.se2018.network.server.rmi.RMIServer;
import it.polimi.se2018.network.server.rmi.RMIServerInterfaceSeenByClient;
import it.polimi.se2018.network.server.rmi.RMISession;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.network.server.socket.SocketServer;
import it.polimi.se2018.view.UIInterface;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.io.Serializable;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The real clients against the real server, on this computer.
 */
class TestConnection {
    private static final int RMI = 0;
    private static final int SOCKET = 1;
    private static final Duration NEVER = Duration.ofHours(1);

    private final Server server = new Server(new RoomSettings(3, NEVER, new GameTimes(NEVER, NEVER)));
    private final List<TestClient> clients = new ArrayList<>();
    private int rmiPort;
    private int socketPort;

    /**
     * View that only remembers what it receives.
     */
    private static class TestClient implements UIInterface {
        private final EventLog received = new EventLog();
        private final AbstractClient network;

        private TestClient(int port, int protocol) {
            network = new ClientFactory().createClient(this, "localhost", port, protocol);
            network.connectToServer();
        }

        @Override
        public void showEventView(EventClient event) {
            received.add(event);
        }

            public void sendEventToNetwork(EventController event) {
            network.sendEventToController(event);
        }
    }

    /**
     * Event that is not of the game.
     */
    private static class Intruder extends EventServer {
        @Override
        public void acceptGeneric(ServerVisitor visitor) {
            throw new IllegalStateException("The intruder has been read");
        }
    }

    @BeforeEach
    void start() throws ServerStartException, IOException {
        SocketServer socketServer = new SocketServer(server, 0);
        server.start(socketServer);
        socketPort = socketServer.getLocalPort();
        rmiPort = freePort();
        server.start(new RMIServer(server, "localhost", rmiPort));
    }

    @AfterEach
    void stop() {
        clients.stream().filter(client -> !client.network.isDown()).forEach(client -> client.network.shutDownClient());
        server.stopServer();
    }

    private static int freePort() throws IOException {
        try (ServerSocket socket = new ServerSocket(0)) {
            return socket.getLocalPort();
        }
    }

    private TestClient connect(int protocol) {
        TestClient client = new TestClient(protocol == RMI ? rmiPort : socketPort, protocol);
        clients.add(client);
        client.received.await(AskLogin.class);
        return client;
    }

    private TestClient login(int protocol, String nickname) {
        TestClient client = connect(protocol);
        client.network.sendEventToController(new LoginRequest(nickname));
        return client;
    }

    @ParameterizedTest
    @ValueSource(ints = {RMI, SOCKET})
    void loginRefusedThenAccepted(int protocol) {
        assertTrue(login(protocol, "Anna").received.await(LoginResponse.class).isLoginSuccessFull());
        TestClient second = login(protocol, "Anna");
        assertFalse(second.received.await(LoginResponse.class).isLoginSuccessFull());
        second.network.sendEventToController(new LoginRequest("Bruno"));
        assertTrue(second.received.await(LoginResponse.class).isLoginSuccessFull());
    }

    @ParameterizedTest
    @ValueSource(ints = {RMI, SOCKET})
    void theGameReachesAllThePlayersAndHearsThem(int protocol) {
        TestClient anna = login(protocol, "Anna");
        anna.received.await(LoginResponse.class);
        TestClient bruno = login(1 - protocol, "Bruno");
        bruno.received.await(LoginResponse.class);
        TestClient carla = login(protocol, "Carla");
        for (TestClient client : List.of(anna, bruno, carla)) {
            assertArrayEquals(new String[]{"Anna", "Bruno", "Carla"},
                    client.received.await(UpdateNamePlayers.class).getPlayerNames());
            client.received.await(StartGame.class);
        }
        // the last one to choose starts the first turn, without this answer
        for (TestClient client : List.of(anna, bruno)) {
            client.sendEventToNetwork(new ControllerSelectInitialWindowPatternCard());
            client.received.await(MessageOk.class);
        }
    }

    @ParameterizedTest
    @ValueSource(ints = {RMI, SOCKET})
    void whoFallsIsAnnouncedAndCanComeBack(int protocol) {
        TestClient anna = login(protocol, "Anna");
        TestClient bruno = login(protocol, "Bruno");
        TestClient carla = login(protocol, "Carla");
        for (TestClient client : clients) client.received.await(StartGame.class);

        bruno.network.shutDownClient();
        assertTrue(bruno.received.await(ConnectionDown.class).isDisconnectionWasRequested());
        for (TestClient client : List.of(anna, carla))
            assertFalse(client.received.await(UpdatePlayerConnectionDuringGame.class).isConnected());

        TestClient back = login(1 - protocol, "Bruno");
        assertFalse(back.received.await(LoginResponse.class).isLogin());
        back.received.await(StartGame.class);
        assertTrue(anna.received.await(UpdatePlayerConnectionDuringGame.class).isConnected());
    }

    @ParameterizedTest
    @ValueSource(ints = {RMI, SOCKET})
    void theClientKnowsThatTheServerStopped(int protocol) {
        TestClient client = connect(protocol);
        server.stopServer();
        assertFalse(client.received.await(ConnectionDown.class).isDisconnectionWasRequested());
        assertTrue(client.network.isDown());
    }

    @ParameterizedTest
    @ValueSource(ints = {RMI, SOCKET})
    void withoutServerTheClientStaysDown(int protocol) throws IOException {
        TestClient client = new TestClient(freePort(), protocol);
        assertFalse(client.received.await(ConnectionDown.class).isDisconnectionWasRequested());
        assertTrue(client.network.isDown());
        client.network.sendEventToController(new LoginRequest("Anna"));
        client.network.shutDownClient();
        assertTrue(client.received.await(ConnectionDown.class).isDisconnectionWasRequested());
    }

    @Test
    void theSocketIsClosedToWhoSendsOtherObjects() throws IOException {
        for (Serializable object : new Serializable[]{new Intruder(), new ArrayList<>(), "text", new LoginRequest("a".repeat(1_000_000))}) {
            try (Socket socket = new Socket("localhost", socketPort)) {
                socket.setSoTimeout(10_000);
                ObjectOutputStream output = new ObjectOutputStream(socket.getOutputStream());
                ObjectInputStream input = new ObjectInputStream(socket.getInputStream());
                IOException closed = assertThrows(IOException.class, () -> {
                    output.writeObject(object);
                    input.readObject();
                });
                assertFalse(closed instanceof SocketTimeoutException);
            }
        }
        assertTrue(login(SOCKET, "Anna").received.await(LoginResponse.class).isLoginSuccessFull());
    }

    @Test
    void aSilentClientDoesNotStopTheOthers() throws IOException {
        try (Socket _ = new Socket("localhost", socketPort)) {
            assertTrue(login(SOCKET, "Anna").received.await(LoginResponse.class).isLoginSuccessFull());
        }
    }

    @Test
    void rmiRefusesOtherObjects() throws Exception {
        RMIClientInterface receiver = new RMIClientInterface() {
            @Override
            public void notifyTheClient(EventClient message) {
                // not needed here
            }

            @Override
            public void ping() {
                // not needed here
            }
        };
        RMIClientInterface reference = (RMIClientInterface) UnicastRemoteObject.exportObject(receiver, 0);
        try {
            RMISession session = ((RMIServerInterfaceSeenByClient) LocateRegistry.getRegistry("localhost", rmiPort)
                    .lookup(RMIServer.SERVICE_NAME)).connect(reference);
            RemoteException refused =
                    assertThrows(RemoteException.class, () -> session.sendEventToServer(new Intruder()));
            assertTrue(refused.toString().contains("REJECTED"), refused::toString);
            session.sendEventToServer(new LoginRequest("Anna"));
            session.disconnect();
        } finally {
            UnicastRemoteObject.unexportObject(receiver, true);
        }
    }
}
