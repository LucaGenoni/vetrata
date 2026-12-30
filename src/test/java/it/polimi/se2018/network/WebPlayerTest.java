package it.polimi.se2018.network;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.network.server.Server;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.network.server.web.WebServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Names, tokens and places of who plays from the web page.
 */
class WebPlayerTest {
    private static final Duration NEVER = Duration.ofHours(1);
    private static final Duration TO_START = Duration.ofSeconds(500);
    private static final String ADA = "token-of-ada-000";
    private static final String BEA = "token-of-bea-000";

    private final Server server = new Server(new RoomSettings(3, TO_START, new GameTimes(NEVER, NEVER)));
    private final WebServer web = new WebServer(server, 0, "PC", "127.0.0.1");

    @BeforeEach
    void start() throws Exception {
        server.start(web);
    }

    @AfterEach
    void stop() {
        server.stopServer();
    }

    private PageClient enter(String name, String token) {
        return PageClient.enter(web.getLocalPort(), name, token);
    }

    private FakePlayer login(String name) {
        FakePlayer player = new FakePlayer(server);
        player.send(new LoginRequest(name));
        return player;
    }

    private static List<?> names(Map<?, ?> view) {
        return ((List<?>) view.get("players")).stream().map(player -> ((Map<?, ?>) player).get("name")).toList();
    }

    private static Object online(Map<?, ?> view, int player) {
        return ((Map<?, ?>) ((List<?>) view.get("players")).get(player)).get("online");
    }

    @Test
    void theWaitingRoomShowsWhoIsThereAndTheTime() {
        login("Socket");
        PageClient ada = enter("Ada", ADA);
        assertEquals(1L, ada.await("welcome").get("seat"));
        Map<?, ?> view = ada.awaitView(shown -> shown.get("secondsLeft") != null);
        assertEquals("lobby", view.get("phase"));
        assertEquals(List.of("Socket", "Ada"), names(view));
        assertEquals(1L, view.get("me"));
        assertTrue((Long) view.get("secondsLeft") > 490);
    }

    @Test
    void whoIsAloneHasNoCountdown() {
        PageClient ada = enter("", ADA);
        assertNull(ada.awaitPhase("lobby").get("secondsLeft"));
        login("Socket").disconnect();
        assertEquals(List.of("Anon1"), names(ada.awaitView(view -> names(view).size() == 1)));
    }

    @Test
    void aRefusedNameCanBeChangedOnTheSameConnection() {
        login("Ada");
        PageClient page = enter("Ada", ADA);
        assertEquals("Questo nome è già usato da un altro giocatore.", page.await("refused").get("text"));
        page.hello("Bea", ADA);
        assertEquals(1L, page.await("welcome").get("seat"));
    }

    @Test
    void reloadingInTheWaitingRoomDoesNotTakeTwoPlaces() {
        enter("Ada", ADA).await("welcome");
        PageClient again = enter("Ada", ADA);
        assertEquals(List.of("Ada"), names(again.awaitPhase("lobby")));
        assertEquals(1, server.getWaitingPlayers());
    }

    @Test
    void theTokenGivesBackThePlaceEvenIfTheOldPageSeemsAlive() {
        PageClient old = enter("Ada", ADA);
        old.await("welcome");
        PageClient bea = enter("Bea", BEA);
        bea.await("welcome");
        login("Socket");
        old.awaitPhase("windows");
        old.send("{\"t\":\"action\",\"action\":{\"type\":\"window\",\"index\":0}}");
        old.awaitView(view -> view.get("phase").equals("windows") && view.get("request").equals("NONE"));

        PageClient again = enter("an old name", ADA);
        assertEquals(0L, again.await("welcome").get("seat"));
        Map<?, ?> view = again.awaitPhase("windows");
        assertEquals(List.of("Ada", "Bea", "Socket"), names(view));
        assertEquals("Il tuo posto è stato ripreso da un'altra pagina.", old.await("refused").get("text"));
        old.await("closed");
        // the absence can be too short to be seen by the others
        bea.awaitView(shown -> online(shown, 0).equals(true));
    }

    @Test
    void theNameIsNotEnoughToTakeThePlaceOfAPage() {
        PageClient ada = enter("Ada", ADA);
        ada.await("welcome");
        PageClient bea = enter("Bea", BEA);
        login("Socket");
        bea.awaitPhase("windows");
        assertEquals("refused", enter("Ada", "another-token-000").next().get("t"));
        ada.leave();
        bea.awaitView(view -> online(view, 0).equals(false));
        assertEquals("refused", enter("Ada", "another-token-000").next().get("t"));
        assertFalse(login("Ada").received.await(LoginResponse.class).isLoginSuccessFull());
        assertEquals(0L, enter("Ada", ADA).await("welcome").get("seat"));
    }

    @Test
    void thePlaceOfTheOtherClientsFollowsTheirRule() {
        FakePlayer socket = login("Socket");
        PageClient ada = enter("Ada", ADA);
        login("Altro");
        ada.awaitPhase("windows");
        socket.disconnect();
        ada.awaitView(view -> online(view, 0).equals(false));
        assertEquals(0L, enter("Socket", BEA).await("welcome").get("seat"));
    }

    @Test
    void theSecretOfTheOthersNeverLeaves() {
        PageClient ada = enter("Ada", ADA);
        ada.await("welcome");
        PageClient bea = enter("Bea", BEA);
        login("Socket");
        for (PageClient page : List.of(ada, bea)) {
            List<?> objectives = (List<?>) page.awaitView(view -> view.get("request").equals("WINDOW")).get("objectives");
            assertEquals(4, objectives.size());
            assertEquals(1, objectives.stream().filter(card -> ((Map<?, ?>) card).get("color") != null).count());
        }
    }

    @Test
    void aMoveOutOfTurnGetsAnAnswer() {
        PageClient ada = enter("Ada", ADA);
        ada.await("welcome");
        enter("Bea", BEA);
        login("Socket");
        ada.awaitView(view -> view.get("request").equals("WINDOW"));
        for (String action : List.of("{\"type\":\"place\"}", "{\"type\":\"answer\",\"info\":[]}", "7")) {
            ada.send("{\"t\":\"action\",\"action\":" + action + "}");
            Map<?, ?> view = ada.awaitView(shown -> ((Map<?, ?>) shown.get("notice")).get("kind").equals("error"));
            assertEquals("WINDOW", view.get("request"));
        }
    }
}
