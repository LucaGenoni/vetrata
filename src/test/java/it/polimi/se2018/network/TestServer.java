package it.polimi.se2018.network;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.ControllerSelectInitialWindowPatternCard;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.StartRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.AskLogin;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageOk;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.StartGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionSetUp;
import it.polimi.se2018.network.server.Server;
import it.polimi.se2018.network.server.room.GameRoom;
import it.polimi.se2018.network.server.room.RoomSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.time.Duration;
import java.util.concurrent.CountDownLatch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Names and rooms, without a real connection.
 */
class TestServer {
    private static final Duration NEVER = Duration.ofHours(1);

    private Server server = new Server(new RoomSettings(3, NEVER, new GameTimes(NEVER, NEVER)));

    @AfterEach
    void stop() {
        server.stopServer();
    }

    private FakePlayer login(String nickname) {
        FakePlayer player = new FakePlayer(server);
        player.send(new LoginRequest(nickname));
        return player;
    }

    private static LoginResponse response(FakePlayer player) {
        return player.received.await(LoginResponse.class);
    }

    private static void assertGameStarts(FakePlayer... players) {
        for (FakePlayer player : players) player.received.await(StartGame.class);
    }

    @Test
    void theFirstPlayerStartsBeforeTheOthersEnter() {
        FakePlayer anna = login("Anna");
        anna.send(new StartRequest());
        assertFalse(anna.getRoom().isStarted(), "Nobody plays alone");
        FakePlayer bruno = login("Bruno");
        bruno.send(new StartRequest());
        assertFalse(anna.getRoom().isStarted(), "Only the first player decides");
        anna.send(new StartRequest());
        assertGameStarts(anna, bruno);
        assertNotSame(anna.getRoom(), login("Clea").getRoom());
    }

    @Test
    void acceptsTheFirstPlayer() {
        LoginResponse response = response(login("Anna"));
        assertTrue(response.isLoginSuccessFull());
        assertEquals("Anna", response.getNickname());
    }

    @Test
    void refusesANameInUse() {
        login("Anna");
        FakePlayer second = login("  anna ");
        assertFalse(response(second).isLoginSuccessFull());
        assertNull(second.getRoom());
        second.send(new LoginRequest("Bruno"));
        assertTrue(response(second).isLoginSuccessFull());
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"", "   "})
    void givesANameToWhoHasNone(String nickname) {
        String first = response(login(nickname)).getNickname();
        assertFalse(first.isBlank());
        assertFalse(first.equals(response(login(nickname)).getNickname()));
    }

    @ParameterizedTest
    @ValueSource(strings = {"abcdefghijklmnopqrstu", "a\tb", "a\u001b[2Jb"})
    void refusesWrongNames(String nickname) {
        assertFalse(response(login(nickname)).isLoginSuccessFull());
    }

    @Test
    void cleansTheSpaces() {
        assertEquals("Anna Rossi", response(login(" Anna   Rossi ")).getNickname());
    }

    @Test
    void ignoresASecondLoginOfTheSameConnection() {
        FakePlayer player = login("Anna");
        player.send(new LoginRequest("Bruno"));
        assertEquals("Anna", player.getNickname());
        assertTrue(response(login("Bruno")).isLoginSuccessFull());
    }

    @Test
    void ignoresTheMovesBeforeTheLoginAndTheGame() {
        FakePlayer player = new FakePlayer(server);
        player.send(chooseWindow());
        player.send(new LoginRequest("Anna"));
        player.send(chooseWindow());
        assertTrue(player.isOnline());
        assertTrue(response(player).isLoginSuccessFull());
    }

    @Test
    void aFullRoomStartsAndTheNextPlayerWaitsInAnother() {
        FakePlayer[] players = {login("Anna"), login("Bruno"), login("Carla")};
        assertGameStarts(players);
        FakePlayer fourth = login("Dario");
        assertTrue(response(fourth).isLoginSuccessFull());
        assertNotSame(players[0].getRoom(), fourth.getRoom());
        assertFalse(fourth.getRoom().isStarted());
    }

    @Test
    void countsWhoWaitsForTheNextGame() {
        assertEquals(0, server.getWaitingPlayers());
        FakePlayer[] players = {login("Anna"), login("Bruno")};
        assertEquals(2, server.getWaitingPlayers());
        FakePlayer third = login("Carla");
        assertGameStarts(players[0], players[1], third);
        assertEquals(0, server.getWaitingPlayers());
    }

    @Test
    void theTimerStartsARoomNotFull() {
        server = new Server(new RoomSettings(4, Duration.ofMillis(50), new GameTimes(NEVER, NEVER)));
        assertGameStarts(login("Anna"), login("Bruno"));
    }

    @Test
    void twoGamesRunTogetherAndTheEndOfOneDoesNotTouchTheOther() {
        FakePlayer anna = login("Anna");
        assertGameStarts(anna, login("Bruno"), login("Carla"));
        FakePlayer dario = login("Dario");
        assertGameStarts(dario, login("Elena"), login("Fabio"));
        GameRoom first = anna.getRoom();
        GameRoom second = dario.getRoom();
        assertNotSame(first, second);

        first.gameEnded();
        server.endGame(first);

        assertTrue(anna.isOnline());
        assertNull(anna.getRoom());
        assertSame(second, dario.getRoom());
        dario.send(chooseWindow());
        dario.received.await(MessageOk.class);
        anna.send(new LoginRequest("Anna"));
        assertTrue(response(anna).isLoginSuccessFull());
        assertNotNull(anna.getRoom());
    }

    @Test
    void whoLeavesTheWaitingRoomFreesHisName() {
        FakePlayer anna = login("Anna");
        FakePlayer bruno = login("Bruno");
        bruno.disconnect();
        anna.received.await(UpdatePlayerConnectionSetUp.class, event -> !event.isConnected());
        assertTrue(response(login("Bruno")).isLoginSuccessFull());
        assertEquals(2, anna.getRoom().getPlayers().size());
    }

    @Test
    void whoFallsDuringTheGameFindsHisPlace() {
        FakePlayer anna = login("Anna");
        FakePlayer bruno = login("Bruno");
        assertGameStarts(anna, bruno, login("Carla"));
        GameRoom room = bruno.getRoom();
        bruno.disconnect();
        assertEquals("Bruno", anna.received.await(UpdatePlayerConnectionDuringGame.class).getName());

        FakePlayer back = login("bruno");
        LoginResponse response = response(back);
        assertTrue(response.isLoginSuccessFull());
        assertFalse(response.isLogin());
        assertEquals("Bruno", response.getNickname());
        assertGameStarts(back);
        assertSame(room, back.getRoom());
        assertEquals(1, room.getPlayers().indexOf(back));
        anna.received.await(UpdatePlayerConnectionDuringGame.class, UpdatePlayerConnectionDuringGame::isConnected);
    }

    /**
     * The new connection can arrive before the server has handled the fall of the old one.
     */
    @Test
    void aFastReturnKeepsTheOrder() {
        FakePlayer anna = login("Anna");
        FakePlayer bruno = login("Bruno");
        assertGameStarts(anna, bruno, login("Carla"));
        for (int i = 0; i < 20; i++) {
            bruno.disconnect();
            bruno = login("Bruno");
            assertTrue(response(bruno).isLoginSuccessFull());
            assertFalse(anna.received.await(UpdatePlayerConnectionDuringGame.class).isConnected());
            assertTrue(anna.received.await(UpdatePlayerConnectionDuringGame.class).isConnected());
        }
    }

    @Test
    void aPlayerCannotMoveForAnother() {
        FakePlayer anna = login("Anna");
        FakePlayer bruno = login("Bruno");
        assertGameStarts(anna, bruno, login("Carla"));
        EventController forged = chooseWindow();
        forged.setPlayerId(anna.getRoom().getPlayers().indexOf(anna));
        forged.setIdGame(77);
        bruno.send(forged);
        bruno.received.await(MessageOk.class);
        anna.sendEventToView(new AskLogin());
        assertFalse(anna.received.typesBefore(AskLogin.class).contains(MessageOk.class));
    }

    @Test
    void aClientThatDoesNotReadDoesNotStopTheOthers() {
        CountDownLatch closed = new CountDownLatch(1);
        FakePlayer slow = new FakePlayer(server, closed);
        slow.send(new LoginRequest("Lento"));
        assertGameStarts(login("Anna"), login("Bruno"));
        for (int i = 0; i <= 1000; i++) slow.sendEventToView(new AskLogin());
        assertFalse(slow.isOnline());
    }

    private static EventController chooseWindow() {
        ControllerSelectInitialWindowPatternCard event = new ControllerSelectInitialWindowPatternCard();
        event.setSelectedIndex(0);
        return event;
    }
}
