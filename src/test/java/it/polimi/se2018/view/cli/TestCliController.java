package it.polimi.se2018.view.cli;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.*;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.dice.DiceStack;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.network.discovery.FoundServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.net.ServerSocket;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class TestCliController {
    private static final int ME = 1;

    private final BlockingQueue<EventServer> sent = new LinkedBlockingQueue<>();
    private final CountDownLatch exited = new CountDownLatch(1);
    private final ByteArrayOutputStream printed = new ByteArrayOutputStream();
    private PipedOutputStream keyboard;
    private CliController view;
    private List<FoundServer> servers = List.of();

    @BeforeEach
    void setUp() throws Exception {
        keyboard = new PipedOutputStream();
        PrintStream out = new PrintStream(printed, true, StandardCharsets.UTF_8);
        view = new CliController(new CliParser(new InputLines(new PipedInputStream(keyboard)), out), out, exited::countDown, () -> servers);
        view.setClient(new FakeClient(view));
    }

    @AfterEach
    void tearDown() throws Exception {
        keyboard.close();
    }

    private void startGame() throws Exception {
        UpdateNamePlayers names = new UpdateNamePlayers(new String[]{"anna", "luca"});
        names.setPlayerId(ME);
        view.showEventView(names);
        DiceStack hand = new DiceStack();
        hand.add(TestCliMessage.dice(DiceColor.RED, 3));
        view.showEventView(new UpdateSinglePlayerHand(ME, hand));
        view.showEventView(new UpdateSingleWindow(ME, TestCliMessage.window()));
        view.showEventView(new UpdateDicePool(hand));
        view.showEventView(new UpdateInitDimRound(new DiceStack[10]));
        view.showEventView(new UpdateSingleTurnRoundTrack(0, hand));
    }

    /** Types an answer once the question is on the screen, like a player does. */
    private void answer(String question, String line) throws Exception {
        waitFor(question);
        keyboard.write((line + "\n").getBytes(StandardCharsets.UTF_8));
        keyboard.flush();
    }

    private void waitFor(String text) throws InterruptedException {
        while (!screen().contains(text)) Thread.sleep(5);
        printed.reset();
    }

    private String screen() {
        return printed.toString(StandardCharsets.UTF_8);
    }

    private <T extends EventServer> T sent(Class<T> type) throws InterruptedException {
        return assertInstanceOf(type, sent.poll(5, TimeUnit.SECONDS));
    }

    @Test
    void cellIsSentFromZero() throws Exception {
        startGame();
        view.showEventView(new SelectCellOfWindow(new boolean[4][5], new int[0][][]));
        answer("Riga", "1");
        answer("Colonna", "5");
        ControllerInfoEffect packet = sent(ControllerInfoEffect.class);
        assertArrayEquals(new int[]{0, 4}, packet.getInfo());
        assertEquals(ME, packet.getPlayerId());
    }

    @Test
    void roundTrackDiceIsSentFromZero() throws Exception {
        startGame();
        view.showEventView(new SelectDiceFromRoundTrack());
        answer("Quale round?", "1");
        answer("Quale dado", "1");
        assertArrayEquals(new int[]{0, 0}, sent(ControllerInfoEffect.class).getInfo());
    }

    @ParameterizedTest
    @CsvSource({"1,1", "2,-1"})
    void incrementIsOneOrMinusOne(String typed, int expected) throws Exception {
        startGame();
        view.showEventView(new SelectIncrementOrDecreaseDice());
        answer("per aumentarlo", typed);
        assertArrayEquals(new int[]{expected}, sent(ControllerInfoEffect.class).getInfo());
    }

    @Test
    void zeroStopsTheMove() throws Exception {
        startGame();
        view.showEventView(new SelectValueDice());
        answer("quale valore", "0");
        sent(ControllerUndoDiceInsert.class);
        view.showEventView(new SelectCellOfWindow(new boolean[4][5], new int[0][][]));
        answer("Riga", "2");
        answer("Colonna", "0");
        sent(ControllerUndoDiceInsert.class);
    }

    @Test
    void refusedMoveIsAskedAgain() throws Exception {
        startGame();
        view.showEventView(new MessageError("Mossa non valida", false));
        view.showEventView(new SelectValueDice());
        answer("quale valore", "6");
        assertArrayEquals(new int[]{6}, sent(ControllerInfoEffect.class).getInfo());
    }

    @Test
    void initialWindowIsSentFromZero() throws Exception {
        startGame();
        view.showEventView(new UpdateInitialWindowPatternCard(ME,
                new WindowPatternCard[]{TestCliMessage.window(), TestCliMessage.window()}));
        view.showEventView(new SelectInitialWindowPatternCard());
        answer("(1-2)", "2");
        assertEquals(1, sent(ControllerSelectInitialWindowPatternCard.class).getSelectedIndex());
    }

    @Test
    void expiredQuestionDoesNotStealTheAnswerOfTheNextTurn() throws Exception {
        startGame();
        view.showEventView(new StartPlayerTurn(1));
        waitFor("Che cosa vuoi fare?");
        view.showEventView(new MoveTimeoutExpired());
        view.showEventView(new WaitYourTurn(0));
        waitFor("Tocca a anna");
        view.showEventView(new StartPlayerTurn(1));
        answer("Che cosa vuoi fare?", "3");
        sent(ControllerEndTurn.class);
        assertTrue(sent.isEmpty());
    }

    @Test
    void messagesDoNotCancelTheQuestion() throws Exception {
        startGame();
        view.showEventView(new StartPlayerTurn(1));
        waitFor("Che cosa vuoi fare?");
        LoginResponse late = new LoginResponse(true, "", true);
        late.setNickname("luca");
        view.showEventView(late);
        answer("Ciao", "3");
        sent(ControllerEndTurn.class);
    }

    @Test
    void lookingAtTheCardsManyTimesReturnsToTheMenu() throws Exception {
        startGame();
        view.showEventView(new StartPlayerTurn(1));
        for (int page = 4; page <= 7; page++) {
            answer("Che cosa vuoi fare?", "" + page);
            answer("Premi Invio", "");
        }
        answer("Che cosa vuoi fare?", "1");
        sent(ControllerMoveDrawAndPlaceDie.class);
    }

    @Test
    void updatesBeforeTheNamesAreHarmless() throws Exception {
        view.showEventView(new UpdateSingleCell(3, 0, 0, null, 0, null));
        view.showEventView(new UpdateSingleToolCardCost(2, 2));
        view.showEventView(new UpdateSingleTurnRoundTrack(4, new DiceStack()));
        view.showEventView(new UpdateSinglePlayerToken(3, 4));
        view.showEventView(new WaitYourTurn(3));
        waitFor("Tocca a Giocatore 4");
        view.showEventView(new StartPlayerTurn(1));
        answer("Che cosa vuoi fare?", "3");
        sent(ControllerEndTurn.class);
    }

    @Test
    void loginCanBeRetried() throws Exception {
        view.showEventView(new AskLogin());
        answer("Il tuo nome", "luca");
        assertEquals("luca", sent(LoginRequest.class).getNickname());
        view.showEventView(new LoginResponse(false, "nome occupato", false));
        answer("0 per riprovare", "0");
        answer("Il tuo nome", "luca2");
        assertEquals("luca2", sent(LoginRequest.class).getNickname());
    }

    @Test
    void endOfInputClosesTheClient() throws Exception {
        view.showEventView(new AskLogin());
        keyboard.close();
        assertTrue(exited.await(5, TimeUnit.SECONDS));
        assertTrue(screen().contains("Input terminato"));
        // closing notifies the view, which must not ask to connect again
        assertFalse(screen().contains("ricollegarti"));
    }

    private void reconnect() throws Exception {
        view.showEventView(new ConnectionDown("persa", false));
        answer("0 per ricollegarti", "0");
    }

    @Test
    void aServerIsChosenFromTheList() throws Exception {
        try (ServerSocket second = new ServerSocket(0)) {
            InetAddress here = InetAddress.getLoopbackAddress();
            servers = List.of(new FoundServer(here, "ALFA", 1, 0, 0), new FoundServer(here, "BETA", second.getLocalPort(), 1, 2));
            reconnect();
            while (!screen().contains("Scegli il server")) Thread.sleep(5);
            assertTrue(screen().contains("1) ALFA (questo computer, porta 1), sala vuota"));
            assertTrue(screen().contains("2) BETA"));
            answer("Scegli il server", "2");
            second.setSoTimeout(5000);
            second.accept().close();
        }
    }

    @Test
    void theAddressCanBeWrittenWithOrWithoutAList() throws Exception {
        reconnect();
        answer("Nessun server trovato", "localhost");
        answer("Porta del server", "1");
        answer("Connessione", "1");
        waitFor("Non è stato possibile contattare il server");
        servers = List.of(new FoundServer(InetAddress.getLoopbackAddress(), "ALFA", 1, 0, 0));
        reconnectAfterFailure();
        answer("Scegli il server", "0");
        waitFor("Indirizzo del server");
    }

    private void reconnectAfterFailure() throws Exception {
        keyboard.write("0\n".getBytes(StandardCharsets.UTF_8));
        keyboard.flush();
    }

    @Test
    void endOfGameWaitsForThePlayerEvenIfTheServerGoesAway() throws Exception {
        startGame();
        view.showEventView(new EndGame());
        view.showEventView(new ConnectionDown("persa", false));
        assertEquals(1, exited.getCount());
        answer("Premi Invio per uscire", "");
        assertTrue(exited.await(5, TimeUnit.SECONDS));
    }

    @Test
    void lostConnectionIsAskedOnlyOnce() throws IOException, InterruptedException {
        view.showEventView(new AskLogin());
        view.showEventView(new ConnectionDown("persa", false));
        view.showEventView(new ConnectionDown("persa", false));
        while (!screen().contains("ricollegarti")) Thread.sleep(5);
        Thread.sleep(50);
        assertEquals(2, screen().split("ricollegarti", -1).length);
        keyboard.write("1\n".getBytes(StandardCharsets.UTF_8));
        keyboard.flush();
        assertTrue(exited.await(5, TimeUnit.SECONDS));
    }

    private class FakeClient extends AbstractClient {
        FakeClient(CliController view) {
            super("localhost", 0, view);
        }

        @Override
        public boolean isDown() {
            return false;
        }

        @Override
        public void shutDownClient() {
            view.showEventView(new ConnectionDown("chiuso", true));
        }

        @Override
        public void sendEventToController(EventServer event) {
            sent.add(event);
        }

        @Override
        public void connectToServer() {
            view.showEventView(new AskLogin());
        }

        @Override
        protected void openConnection() {
        }

        @Override
        protected void listen() {
        }

        @Override
        protected void deliver(EventServer event) {
        }

        @Override
        protected void closeConnection() {
        }
    }
}
