package it.polimi.se2018.view.gui;

import it.polimi.se2018.network.client.ClientFactory;
import it.polimi.se2018.network.PageClient;
import it.polimi.se2018.network.discovery.FoundServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.time.Duration;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import java.util.List;
import java.util.stream.IntStream;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Plays on the scene against a true controller, without a screen and without a network.
 */
class TestGui {

    private final MemoryServer server = new MemoryServer();

    @BeforeAll
    static void startToolkit() {
        assumeTrue(GuiDriver.startToolkit(), "JavaFX can't draw texts on this machine");
    }

    @AfterEach
    void closeServer() {
        server.close();
        GuiDriver.closeAll();
    }

    private GuiDriver login(String nickname) {
        GuiDriver player = new GuiDriver(server);
        player.login(nickname);
        player.awaitText("Sala d'attesa");
        return player;
    }

    private static void assertClean(GuiDriver player) {
        assertEquals(List.of(), player.brokenTexts());
        assertEquals(List.of(), player.paleTexts());
        assertEquals(0, player.countImages());
    }

    @Test
    void aRefusedNameCanBeChanged() {
        GuiDriver player = new GuiDriver(server);
        player.login(MemoryServer.TAKEN_NAME);
        player.awaitText("già di un altro");
        player.write("Ada");
        player.press("Entra");
        player.awaitText("Ada (tu)");
        assertClean(player);
    }

    private static FoundServer found(String address, String name, int waiting) {
        try {
            return new FoundServer(InetAddress.getByName(address), name, 16180, 31415, waiting);
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    @Test
    void aServerIsChosenWithOneClick() {
        List<String> chosen = new CopyOnWriteArrayList<>();
        AtomicReference<List<FoundServer>> network = new AtomicReference<>(List.of());
        GuiDriver player = new GuiDriver((view, ip, port, rmi0socket1) -> {
            chosen.add(ip + " " + port + " " + rmi0socket1);
            return server.createClient(view, ip, port, rmi0socket1);
        }, network::get);
        player.awaitText("Nessun server trovato");
        assertClean(player);
        network.set(List.of(found("127.0.0.1", "ALFA", 0), found("192.168.100.200", "W".repeat(32), 255)));
        player.awaitText("192.168.100.200, porta 16180");
        assertTrue(player.shows("Questo computer, porta 16180"));
        assertTrue(player.shows("255 in attesa"));
        assertClean(player);
        player.chooseServer(1);
        player.awaitText("Scegli un nome");
        assertEquals(List.of("192.168.100.200 16180 1"), chosen);
    }

    @Test
    void theSearchDoesNotStopTheScene() throws InterruptedException {
        CountDownLatch blocked = new CountDownLatch(1);
        CountDownLatch left = new CountDownLatch(1);
        GuiDriver player = new GuiDriver(server::createClient, () -> {
            blocked.countDown();
            try {
                Thread.sleep(Duration.ofHours(1));
            } catch (InterruptedException _) {
                left.countDown();
                Thread.currentThread().interrupt();
            }
            return List.of();
        });
        assertTrue(blocked.await(10, TimeUnit.SECONDS));
        player.awaitText("Cerco i server");
        player.login("Ada");
        player.awaitText("Sala d'attesa");
        assertTrue(left.await(10, TimeUnit.SECONDS), "The search goes on after the first screen");
    }

    @Test
    void aLostConnectionGoesBackToTheStartWithTheReason() {
        GuiDriver player = login("Ada");
        server.dropConnection(0);
        player.awaitText("La connessione con il server è caduta");
        assertTrue(player.shows("stesso nome: Ada"));
        player.press("Collegati");
        player.awaitText("Scegli un nome");
        assertClean(player);
    }

    @Test
    void leavingTheWaitingRoomTellsTheServer() {
        GuiDriver player = login("Ada");
        player.press("Esci");
        player.awaitText("Vuoi uscire dalla partita?");
        assertTrue(server.isConnected(0));
        player.press("Lascia la partita");
        player.awaitText("Indirizzo del server");
        GuiDriver.await(() -> !server.isConnected(0));
        assertFalse(player.shows("come richiesto"));
    }

    /**
     * Starts a game with this card and chooses the windows. The first turn is of the first player.
     */
    private List<GuiDriver> startGameWith(String toolCard) {
        List<GuiDriver> players = List.of(login("Ada"), login("Bea"));
        server.startGame(MemoryServer.seedWith(toolCard), "Ada", "Bea");
        players.forEach(player -> player.click(".card.selectable", 0));
        players.forEach(player -> player.awaitText("Riserva"));
        return players;
    }

    /**
     * The points of a die appear in places that are always kept for them.
     */
    @Test
    void nothingMovesWhenADieIsTaken() {
        GuiDriver ada = startGameWith("Lima").getFirst();
        String parts = ".card, .card .label.strong, .card .picture, .badge.points, .badge.no-points, .mine .cell, .status, .player";
        List<String> before = ada.places(parts);
        ada.click(".die.selectable", 0);
        ada.awaitText("Scegli la casella");
        assertEquals(before, ada.places(parts));
        assertTrue(ada.hasButton("Rimetti il dado"));
    }

    /**
     * The board is large in a large window, and never ends out of a small one.
     */
    @Test
    void theBoardFollowsTheSizeOfTheWindow() {
        GuiDriver ada = startGameWith("Lima").getFirst();
        assertEquals(1, ada.getZoom(), "The board does not fit in the size it was designed for");
        ada.resize(2160, 1080);
        assertEquals(1.5, ada.getZoom());
        assertClean(ada);
        ada.resize(960, 600);
        assertTrue(ada.getZoom() <= 0.75);
        assertClean(ada);
        ada.resize(1000, 900);
        assertClean(ada);
        ada.resize(1600, 600);
        assertClean(ada);
    }

    @Test
    void aToolCardCanBeUsedOrLeft() {
        GuiDriver ada = startGameWith("Lima").getFirst();
        ada.useToolCard("Lima");
        ada.awaitText("La stai usando");
        assertTrue(ada.shows("Costo 2"));
        assertEquals(0, ada.count(".card.selectable"));
        assertClean(ada);
        ada.press("Annulla la carta");
        ada.awaitText("Mossa annullata");
        assertFalse(ada.shows("Costo 2"));

        ada.useToolCard("Lima");
        ada.click(".die.selectable", 0);
        GuiDriver.await(() -> ada.hasButton("Aumenta di 1") || ada.hasButton("Diminuisci di 1"));
        ada.press(ada.hasButton("Aumenta di 1") ? "Aumenta di 1" : "Diminuisci di 1");
        AutoPlayer.place(ada);
        assertTrue(ada.shows("Costo 2"));
        assertClean(ada);
    }

    /**
     * The turned die can be equal to another one of the draft pool: without the text it would look like a copy.
     */
    @Test
    void aDieChangedByACardIsExplained() {
        GuiDriver ada = startGameWith("Capriola").getFirst();
        ada.click(".die.selectable", 0);
        ada.awaitText("Scegli la casella");
        assertFalse(ada.shows(" ora è "));
        ada.useToolCard("Capriola");
        ada.awaitText(" ora è ");
        assertClean(ada);
        ada.press("Annulla la carta");
        ada.awaitText("Mossa annullata");
        assertFalse(ada.shows(" ora è "));
    }

    @Test
    void aToolCardAsksForTheValue() {
        GuiDriver ada = startGameWith("Cambio di vetro").getFirst();
        ada.useToolCard("Cambio di vetro");
        ada.click(".die.selectable", 0);
        ada.awaitText("scegli il valore");
        assertFalse(ada.hasButton("Annulla la carta"), "The new die has been seen");
        assertClean(ada);
        ada.press("6");
        AutoPlayer.place(ada);
        ada.awaitText("Mossa conclusa");
    }

    @Test
    void aToolCardAsksForADieOfTheRoundTrack() {
        List<GuiDriver> players = startGameWith("Baratto");
        for (int player : new int[]{0, 1, 1, 0}) players.get(player).press("Passa il turno");
        GuiDriver bea = players.get(1);
        bea.awaitText("Round 2 di 10");
        bea.awaitText("Punti in questo momento");
        bea.useToolCard("Baratto");
        bea.click(".die.selectable", 0);
        bea.awaitText("scegli un dado del tracciato");
        bea.click(".die.selectable", 4);
        bea.awaitText("cegli la casella");
        assertClean(bea);
    }

    @Test
    void aPlacedDieCanBeTakenBack() {
        GuiDriver ada = startGameWith("Restauro").getFirst();
        ada.click(".die.selectable", 0);
        GuiDriver.await(() -> ada.count(".gain") > 0);
        assertEquals(ada.count(".cell.selectable"), ada.count(".cell > .gain"));
        assertTrue(ada.shows("casella riempita"));
        assertEquals(ada.count(".card.gaining"), ada.count(".card .gain"));
        AutoPlayer.place(ada);
        ada.press("Riprendi il dado");
        GuiDriver.await(() -> ada.count(".cell.selectable") > 0);
        ada.press("Rimetti il dado");
        ada.awaitText("Mossa annullata");
        assertFalse(ada.hasButton("Rimetti il dado"));
        assertClean(ada);
    }

    @Test
    void anyoneCanAskForABreak() {
        List<GuiDriver> players = startGameWith("Restauro");
        GuiDriver ada = players.getFirst();
        GuiDriver bea = players.getLast();
        ada.click(".die.selectable", 0);
        GuiDriver.await(() -> ada.count(".cell.selectable") > 0);
        bea.press("Pausa");
        ada.awaitText("Bea ha messo in pausa la partita.");
        assertFalse(ada.hasButton("Riprendi"));
        assertFalse(ada.hasButton("Passa il turno"));
        assertEquals(0, ada.count(".selectable"));
        assertClean(ada);
        assertClean(bea);
        bea.press("Riprendi");
        GuiDriver.await(() -> ada.count(".cell.selectable") > 0);
        AutoPlayer.place(ada);
    }

    @Test
    void whoComesBackFindsTheGameAgain() {
        List<GuiDriver> players = List.of(login("Ada"), login("Bea"), login("Clea"));
        server.startGame(1, "Ada", "Bea", "Clea");
        players.forEach(player -> player.click(".card.selectable", 0));
        GuiDriver ada = players.getFirst();
        ada.awaitText("Tocca a te");
        assertTrue(ada.shows("\u00d7 0"), "The objectives say that they count more than once");
        AutoPlayer.playTurn(ada);
        int dice = ada.count(".cell > .die");

        server.dropConnection(0);
        players.getLast().awaitText("Assente");
        ada.login("Ada");
        ada.awaitText("Tocca a Bea");
        GuiDriver.await(() -> !players.getLast().shows("Assente"));
        assertEquals(dice, ada.count(".cell > .die"));
        assertClean(ada);
        for (int player : new int[]{1, 2, 2, 1}) players.get(player).press("Passa il turno");
        ada.awaitText("Tocca a te");
    }

    @Test
    void whoIsAloneWaitsAndThenWins() {
        GuiDriver ada = startGameWith("Restauro").getFirst();
        ada.awaitText("1:30");
        server.dropConnection(1);
        ada.awaitText("Assente");
        assertTrue(ada.shows("Tocca a te"), "The turn goes on");
        ada.press("Passa il turno");
        ada.awaitText("Si aspetta il rientro di Bea");
        ada.awaitText("1:00");
        assertFalse(ada.hasButton("Passa il turno") && ada.count(".status.mine") > 0);
        assertClean(ada);
        server.expireTurn();
        ada.awaitText("Sei l'ultimo giocatore connesso");
        ada.awaitText("La partita è finita");
        assertFalse(ada.hasButton("Passa il turno"));
        assertClean(ada);
    }

    @Test
    void whoHostsInvitesThePhones() {
        List<String> opened = new CopyOnWriteArrayList<>();
        HostedServer hosted = GuiDriver.newHostedServer(Duration.ofHours(1));
        GuiDriver ada = GuiDriver.ofHost(hosted, opened::add);
        try {
            ada.press("Ospita una partita");
            GuiDriver.await(() -> ada.hasButton("Entra"));
            ada.write("Ada");
            ada.press("Entra");
            ada.awaitText("Ada (tu)");
            int port = hosted.get().getWebPort();
            PageClient bea = PageClient.enter(port, "Bea", "token-of-bea-000");
            ada.awaitText("Bea");
            assertClean(ada);

            ada.awaitText("Sulla stessa Wi-Fi");
            ada.awaitText("non si è creato da solo");
            assertClean(ada);
            ada.press("Apri nel browser");
            ada.awaitText("Lasciala aperta");
            assertClean(ada);
            assertEquals(List.of("http://localhost:" + port + "/#bridge"), opened);
            ada.press("Chiudi");

            CountDownLatch closed = new CountDownLatch(1);
            ada.close(closed::countDown);
            ada.awaitText("finisce per tutti");
            assertEquals(1, closed.getCount());
            ada.press("Chiudi il gioco");
            assertEquals(0, closed.getCount());
            ada.stop();
            assertEquals("closed", bea.await("closed").get("t"));
        } finally {
            hosted.close();
        }
    }

    /**
     * Hosts a game with a hidden page that gives this link.
     */
    private static void hostWith(String link, boolean online, Consumer<GuiDriver> check) {
        AtomicInteger open = new AtomicInteger();
        HostedServer hosted = GuiDriver.newHostedServer(Duration.ofHours(1), new RemoteInvite(url -> {
            open.incrementAndGet();
            String page = url.replace("/#bridge=", "/invite/") + "/" + URLEncoder.encode(link, StandardCharsets.UTF_8);
            try (InputStream answer = URI.create(page).toURL().openStream()) {
                answer.readAllBytes();
            }
            return open::decrementAndGet;
        }, _ -> online));
        GuiDriver ada = GuiDriver.ofHost(hosted, _ -> {
        });
        try {
            ada.press("Ospita una partita");
            GuiDriver.await(() -> ada.hasButton("Entra"));
            ada.press("Entra");
            check.accept(ada);
            assertClean(ada);
            ada.stop();
            assertEquals(0, open.get(), "The hidden page is closed with the program");
        } finally {
            hosted.close();
        }
    }

    @Test
    void theInviteForTheOtherNetworksIsReadyByItself() {
        hostWith("https://site.example/vetrata/#s=" + "x".repeat(28), true, ada -> {
            GuiDriver.await(() -> ada.count(".no-qr") == 0 || ada.count(".qr") == 1 && ada.count(".no-qr") == 1 && !ada.shows("Preparo"));
            assertFalse(ada.hasButton("Riprova"));
            ada.press("Copia il link");
            ada.awaitText("Link copiato");
        });
    }

    @Test
    void aPublicPageThatDoesNotAnswerIsExplained() {
        hostWith("https://site.example/vetrata/#s=" + "x".repeat(28), false, ada -> {
            ada.awaitText("per ora si entra solo dalla stessa Wi-Fi");
            assertTrue(ada.hasButton("Riprova"));
        });
    }

    @Test
    void whoHostsStartsWhenEveryoneIsThere() {
        HostedServer hosted = GuiDriver.newHostedServer(Duration.ofHours(1));
        GuiDriver ada = GuiDriver.ofHost(hosted, _ -> {
        });
        try {
            ada.press("Ospita una partita");
            GuiDriver.await(() -> ada.hasButton("Entra"));
            ada.write("Ada");
            ada.press("Entra");
            ada.awaitText("Ada (tu)");
            assertFalse(ada.hasButton("Comincia la partita"));
            PageClient.enter(hosted.get().getWebPort(), "Bea", "token-of-bea-000");
            GuiDriver.await(() -> ada.hasButton("Comincia la partita"));
            assertClean(ada);
            ada.press("Comincia la partita");
            ada.awaitText("Scegli la vetrata");
        } finally {
            ada.stop();
            hosted.close();
        }
    }

    /** Two windows and a true server: at the end each one plays the game again. */
    @Test
    void aGameOfTheProgramIsVerified() throws Exception {
        HostedServer hosted = GuiDriver.newHostedServer(Duration.ofHours(1));
        GuiDriver ada = GuiDriver.ofHost(hosted, _ -> {
        });
        GuiDriver bea = new GuiDriver(new ClientFactory()::createClient, () -> hosted.get() == null ? List.of()
                : List.of(new FoundServer(InetAddress.getLoopbackAddress(), "PC", hosted.get().getSocketPort(), 0, 1)));
        try {
            ada.press("Ospita una partita");
            GuiDriver.await(() -> ada.hasButton("Entra"));
            ada.write("Ada");
            ada.press("Entra");
            ada.awaitText("Ada (tu)");
            bea.chooseServer(0);
            GuiDriver.await(() -> bea.hasButton("Entra"));
            bea.write("Bea");
            bea.press("Entra");
            ada.press("Comincia la partita");
            for (GuiDriver player : List.of(ada, bea)) {
                player.awaitText("Scegli la vetrata");
                player.click(".card.selectable", 0);
            }
            GuiDriver.await(() -> ada.hasButton("Passa il turno") || bea.hasButton("Passa il turno"));
            while (!ada.shows("Punti totali")) {
                AutoPlayer.playTurn(ada);
                AutoPlayer.playTurn(bea);
            }
            for (GuiDriver player : List.of(ada, bea)) {
                player.awaitText("Partita verificata");
                assertClean(player);
            }
        } finally {
            ada.stop();
            bea.stop();
            hosted.close();
        }
    }

    @Test
    void theServerStaysOnWhenWhoHostsLeavesTheRoom() {
        HostedServer hosted = GuiDriver.newHostedServer(Duration.ofHours(1));
        GuiDriver ada = GuiDriver.ofHost(hosted, _ -> {
        });
        try {
            for (int i = 0; i < 2; i++) {
                ada.press("Ospita una partita");
                GuiDriver.await(() -> ada.hasButton("Entra"));
                ada.press("Entra");
                ada.awaitText("(tu)");
                assertTrue(ada.shows("Sulla stessa Wi-Fi"));
                ada.press("Esci");
                ada.press("Lascia la partita");
                GuiDriver.await(() -> !hosted.hasPlayers());
            }
            CountDownLatch closed = new CountDownLatch(1);
            ada.close(closed::countDown);
            assertEquals(0, closed.getCount(), "Nobody loses a game");
        } finally {
            hosted.close();
        }
    }

    @Test
    void whoDoesNotHostHasNoInvites() {
        assertFalse(login("Ada").shows("Sulla stessa Wi-Fi"));
    }

    @Test
    void aServerThatDoesNotStartIsExplained() {
        GuiDriver ada = new GuiDriver(server);
        ada.press("Ospita una partita");
        ada.awaitText("Non è stato possibile avviare la partita");
        assertClean(ada);
        assertTrue(ada.hasButton("Ospita una partita"));
    }

    @Test
    void theAddressCanBeWritten() {
        GuiDriver ada = new GuiDriver(server);
        ada.press("Inserisci l'indirizzo");
        ada.awaitText("Tipo di collegamento");
        assertClean(ada);
    }

    @Test
    void theGuideIsReadPageByPage() {
        GuiDriver ada = new GuiDriver(server);
        ada.press("Come si gioca");
        for (String title : new String[]{"Lo scopo", "Il primo dado", "Gli altri dadi", "Le caselle", "I dadi vicini", "Il round",
                "Il tuo turno", "Le carte strumento", "Se cambi idea", "I punti"}) {
            ada.awaitText(title);
            assertClean(ada);
            ada.press("Avanti");
        }
        ada.awaitText("Se si pareggia");
        assertClean(ada);
        ada.press("Ho capito");
        GuiDriver.await(() -> !ada.shows("Se si pareggia"));
    }

    @Test
    void playsAGame() {
        GuiDriver ada = login("Ada");
        GuiDriver bea = login("Bea");
        server.startGame(1, "Ada", "Bea");
        ada.awaitText("Scegli la vetrata");
        assertClean(ada);
        ada.click(".card.selectable", 2);
        ada.awaitText("Vetrata scelta");
        bea.click(".card.selectable", 0);
        ada.awaitText("Tocca a te");
        bea.awaitText("Tocca a Ada");
        assertFalse(bea.hasButton("Passa il turno"));

        changesDie(ada);
        cancel(ada);
        timeOver(ada, bea);
        playToTheEnd(ada, bea);
    }

    private void changesDie(GuiDriver ada) {
        int dice = ada.count(".die.selectable");
        for (int i = 0; i < 2; i++) {
            ada.click(".die.selectable", 1);
            GuiDriver.await(() -> ada.count(".cell.selectable") > 0);
        }
        assertTrue(ada.count(".cell.selectable") <= 14, "The first die goes on the edge");
        assertEquals(dice - 1, ada.count(".die.selectable"));
        assertClean(ada);
    }

    private void cancel(GuiDriver ada) {
        ada.press("Rimetti il dado");
        ada.awaitText("Mossa annullata");
        assertEquals(0, ada.count(".cell.selectable"));
        assertTrue(ada.shows("Nessuno"), "No die in hand");
    }

    private void timeOver(GuiDriver ada, GuiDriver bea) {
        ada.click(".die.selectable", 0);
        GuiDriver.await(() -> ada.count(".cell.selectable") > 0);
        server.expireTurn();
        ada.awaitText("Il tempo a disposizione è scaduto");
        bea.awaitText("Tocca a te");
        assertEquals(0, ada.count(".cell.selectable"));
        assertFalse(ada.hasButton("Rimetti il dado"));
        assertFalse(ada.hasButton("Passa il turno"));
        assertClean(ada);
    }

    private void playToTheEnd(GuiDriver ada, GuiDriver bea) {
        for (int turn = 0; turn < 100 && !ada.hasButton("Guarda il tavolo"); turn++) {
            AutoPlayer.playTurn(ada);
            AutoPlayer.playTurn(bea);
        }
        assertClean(ada);
        ada.press("Guarda il tavolo");
        ada.awaitText("La partita è finita");
        assertTrue(ada.shows("Round 10 di 10"));
        assertEquals(1, ada.getZoom());
        assertClean(ada);
        ada.click(".card.objective", 3);
        assertTrue(ada.count(".cell.source-cell") > 0, "The dice of the secret objective are pointed out");
        assertClean(ada);
        assertEquals(0, ada.count(".player .cell.source-cell"), "The private objective says nothing about the others");
        ada.click(".card.objective", 3);
        assertEquals(0, ada.count(".cell.source-cell"));
        int[] marked = IntStream.range(0, 3).map(objective -> {
            ada.click(".card.objective", objective);
            return ada.count(".player .cell.source-cell");
        }).toArray();
        ada.click(".card.objective", 2);
        assertTrue(IntStream.of(marked).sum() > 0, "The points of the others are pointed out too");
        ada.press("Vedi lo schema");
        assertEquals(0, ada.count(".mine .cell .die"));
        assertClean(ada);
        ada.press("Vedi i dadi");
        assertTrue(ada.count(".mine .cell .die") > 0);
        assertTrue(ada.shows("Senza segreto: ") && ada.shows("\u00b0 con "));
        server.dropConnection(0);
        ada.press("Classifica");
        ada.press("Torna all'inizio");
        ada.awaitText("Indirizzo del server");
    }
}
