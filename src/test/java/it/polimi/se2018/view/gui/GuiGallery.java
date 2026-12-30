package it.polimi.se2018.view.gui;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.Countdown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.MessageError;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectIncrementOrDecreaseDice;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectValueDice;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionSetUp;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.UpdateAllToolCard;
import it.polimi.se2018.model.card.Deck;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.network.PageClient;
import it.polimi.se2018.network.discovery.FoundServer;
import javafx.application.Platform;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Random;
import java.util.concurrent.CancellationException;
import java.util.stream.Stream;

/**
 * Not a test: plays with four players and saves a picture of each screen, with the longest texts of the deck.
 * The arguments are the folder of the pictures and, if not four, the number of players, up to six.
 */
class GuiGallery {

    private static final String[] ALL_NAMES = {"Luca", "Massimiliano-Giorgio", "Maria Antonietta B.", "Ada",
            "Wolfango Mommsenwww", "Annunziata Del Bosco"};

    private static final int[][] WINDOWS = {{1920, 1009}, {1366, 700}, {960, 600}, {1000, 900}, {1600, 600}};

    private static final int TOOL_CARDS = 12;
    private static final long SEED = 3;

    private final Path folder;
    private final String[] names;
    private final MemoryServer server = new MemoryServer();
    private final List<GuiDriver> players = new ArrayList<>();
    private boolean broken;

    private GuiGallery(Path folder, int players) {
        this.folder = folder;
        names = Arrays.copyOf(ALL_NAMES, players);
    }

    public static void main(String[] args) {
        GuiDriver.startToolkit();
        GuiGallery gallery = new GuiGallery(Path.of(args[0]), args.length > 1 ? Integer.parseInt(args[1]) : 4);
        try {
            gallery.host();
            gallery.beforeTheGame();
            gallery.chooseWindows();
            gallery.requests();
            gallery.play();
        } finally {
            gallery.server.close();
            Platform.exit();
        }
        if (gallery.broken) throw new IllegalStateException("Some texts do not fit");
    }

    private void picture(GuiDriver player, String name) {
        player.savePicture(folder, name);
        List<String> texts = new ArrayList<>(player.brokenTexts());
        texts.addAll(player.paleTexts());
        System.out.println(name + ": zoom " + player.getZoom());
        if (!texts.isEmpty()) {
            broken = true;
            System.out.println(name + ": " + texts);
        }
    }

    private void beforeTheGame() {
        for (int i = 0; i < names.length; i++) players.add(new GuiDriver(server));
        GuiDriver first = players.getFirst();
        picturesOfTheServers();
        first.awaitText("Nessun server trovato");
        picture(first, "01-nessun-server");
        first.press("Come si gioca");
        for (int i = 1; i <= 11; i++) {
            picture(first, "00-guida-" + i);
            if (i < 11) first.press("Avanti");
        }
        first.press("Chiudi");
        first.press("Inserisci l'indirizzo");
        picture(first, "01-indirizzo-a-mano");
        first.press("Collegati");
        GuiDriver.await(() -> first.hasButton("Entra"));
        first.write(MemoryServer.TAKEN_NAME);
        first.press("Entra");
        first.awaitText("già di un altro");
        picture(first, "02-nome-rifiutato");
        first.write(names[0]);
        first.press("Entra");
        for (int i = 1; i < names.length; i++) players.get(i).login(names[i]);
        for (String name : names) server.deliver(0,
                new UpdatePlayerConnectionSetUp(name, true));
        first.awaitText("Ada");
        server.deliver(0, new Countdown(Duration.ofSeconds(20)));
        first.awaitText("fra 20");
        picture(first, "03-sala-attesa");
    }

    private void host() {
        HostedServer hosted = GuiDriver.newHostedServer(Duration.ofSeconds(20), new RemoteInvite(url -> {
            String link = "https%3A%2F%2Flucagenoni.github.io%2Fvetrata%2F%23s%3D" + "Ab3-".repeat(7);
            URI.create(url.replace("/#bridge=", "/invite/") + "/" + link).toURL().openStream().close();
            return () -> {
            };
        }, _ -> true));
        GuiDriver host = GuiDriver.ofHost(hosted, _ -> {
        });
        host.press("Ospita una partita");
        GuiDriver.await(() -> host.hasButton("Entra"));
        host.write(names[1]);
        host.press("Entra");
        host.awaitText(names[1]);
        picture(host, "20-ospite-da-solo");
        int port = hosted.get().getWebPort();
        for (int i = 2; i < names.length; i++) PageClient.enter(port, names[i], "token-of-the-page-" + i);
        for (int i = 2; i < names.length; i++) host.awaitText(names[i]);
        picture(host, "21-ospite-sala-attesa");
        host.close(() -> {
        });
        picture(host, "24-conferma-chiusura");
        host.stop();
    }

    private void picturesOfTheServers() {
        GuiDriver player = new GuiDriver(server::createClient, () -> List.of(
                found(127, 0, 0, 1, "PC-DI-LUCA", 0),
                found(192, 168, 100, 200, "Portatile-di-Massimiliano-Giorgi", 3),
                found(192, 168, 1, 7, "DESKTOP-8F3KQ2A", 1)));
        player.awaitText("PC-DI-LUCA");
        picture(player, "01-server-trovati");
        GuiDriver waiting = new GuiDriver((_, _, _, _) -> {
            throw new CancellationException("Too slow to answer");
        }, () -> List.of(found(192, 168, 1, 7, "DESKTOP-8F3KQ2A", 1)));
        waiting.chooseServer(0);
        waiting.awaitText("Non è stato possibile");
        picture(waiting, "01-server-irraggiungibile");
    }

    private static FoundServer found(int a, int b, int c, int d, String name, int waiting) {
        try {
            byte[] address = {(byte) a, (byte) b, (byte) c, (byte) d};
            return new FoundServer(InetAddress.getByAddress(address), name, 16180, 31415, waiting);
        } catch (UnknownHostException ex) {
            throw new IllegalArgumentException(ex);
        }
    }

    private void chooseWindows() {
        server.startGame(SEED, names);
        for (int i = 0; i < names.length; i++) server.deliver(i, longestToolCards());
        GuiDriver first = players.getFirst();
        first.awaitText("Scegli la vetrata");
        picture(first, "04-scelta-vetrata");
        first.click(".card.selectable", 1);
        first.awaitText("Vetrata scelta");
        picture(first, "05-vetrata-scelta");
        for (GuiDriver player : players.subList(1, players.size())) player.click(".card.selectable", 0);
        first.awaitText("Tocca a te");
        picture(first, "06-mio-turno");
        picture(players.get(1), "07-turno-di-un-altro");
    }

    private void requests() {
        GuiDriver first = players.getFirst();
        first.click(".die.selectable", 0);
        first.awaitText("Scegli la casella");
        picture(first, "08-scelta-casella");
        GuiDriver.await(() -> players.get(1).shows("In mano"));
        picture(players.get(1), "08-dado-di-un-altro");
        server.deliver(0, new MessageError("Il dado deve toccare un altro dado, anche in diagonale", false));
        GuiDriver.await(() -> first.count(".notice.error") == 1);
        picture(first, "09-mossa-rifiutata");
        server.deliver(0, new SelectValueDice());
        first.awaitText("Scegli il valore");
        picture(first, "10-scelta-valore");
        server.deliver(0, new SelectIncrementOrDecreaseDice());
        first.awaitText("Aumenta o diminuisci");
        picture(first, "11-aumenta-o-diminuisci");
        first.press("Rimetti il dado");
        first.awaitText("Mossa annullata");
        first.click(".card.selectable", 0);
        first.awaitText("La stai usando");
        picture(first, "12-carta-in-uso");
        players.get(1).press("Pausa");
        first.awaitText("in pausa");
        picture(first, "12-pausa-di-un-altro");
        picture(players.get(1), "12-pausa");
        players.get(1).press("Riprendi");
        GuiDriver.await(() -> !first.shows("in pausa"));
        first.awaitText("La stai usando");
        server.expireTurn();
        first.awaitText("scaduto");
        server.deliver(0, new UpdatePlayerConnectionDuringGame(names[2], false));
        first.awaitText("Assente");
        picture(first, "13-tempo-scaduto-e-scollegato");
        first.press("Esci");
        first.awaitText("Vuoi uscire");
        picture(first, "14-conferma-uscita");
        first.press("Rimani");
    }

    private void play() {
        GuiDriver first = players.getFirst();
        for (int turn = 0; !first.shows("Punti Totali") && !first.shows("Punti totali"); turn++) {
            if (turn > 400) throw new IllegalStateException("Nobody can move: " + players.stream().map(GuiDriver::prompt).toList());
            for (GuiDriver player : players) AutoPlayer.playTurn(player);
            if (turn == 9) picture(first, "15-meta-partita");
        }
        picture(first, "16-classifica");
        picture(players.get(1), "17-classifica-di-un-altro");
        first.press("Guarda il tavolo");
        first.awaitText("La partita è finita");
        picture(first, "18-tavolo-finale");
        for (int i = 0; i < 4; i++) {
            first.click(".card.objective", i);
            picture(first, "18-tavolo-obiettivo-" + i);
        }
        first.press("Vedi lo schema");
        picture(first, "18-tavolo-schema");
        first.press("Vedi i dadi");
        for (int[] size : WINDOWS) {
            first.resize(size[0], size[1]);
            picture(first, "19-tavolo-" + size[0] + "x" + size[1]);
        }
        server.dropConnection(1);
        players.get(1).awaitText("posto numero");
    }

    private static UpdateAllToolCard longestToolCards() {
        Deck deck = new Deck(new Random());
        return new UpdateAllToolCard(Stream.generate(deck::drawToolCard).limit(TOOL_CARDS)
                .sorted(Comparator.comparingInt((ToolCard card) -> card.getDescription().length()).reversed())
                .limit(3).toArray(ToolCard[]::new));
    }
}
