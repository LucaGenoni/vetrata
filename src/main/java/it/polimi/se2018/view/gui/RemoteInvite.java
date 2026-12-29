package it.polimi.se2018.view.gui;

import it.polimi.se2018.network.server.LocalServer;
import it.polimi.se2018.view.gui.stage.InviteState;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The invitation for who is on another network. Only a browser can open the direct connections of the phones, so a
 * hidden one opens the page of the server of this program, which gives back the link.
 */
class RemoteInvite {
    private static final Logger LOGGER = Logger.getLogger(RemoteInvite.class.getName());
    private static final long SECONDS_TO_OPEN = 40;
    private static final Duration TIME_TO_ANSWER = Duration.ofSeconds(10);

    private final HiddenBrowser browser;
    private final Predicate<String> isOnline;
    private HiddenBrowser.Page page;
    private InviteState state;
    private Consumer<InviteState> onChange = _ -> {
    };

    /**
     * @param isOnline tells if a guest that opens the link finds the page.
     */
    RemoteInvite(HiddenBrowser browser, Predicate<String> isOnline) {
        this.browser = browser;
        this.isOnline = isOnline;
    }

    /**
     * Prepares the link, unless it is already there. It answers from another thread.
     *
     * @param listener receives the state now and every time it changes.
     */
    synchronized void open(LocalServer server, Consumer<InviteState> listener) {
        onChange = listener;
        if (state != null && state.problem() == null) {
            listener.accept(state);
            return;
        }
        change(InviteState.PREPARING);
        CompletableFuture<String> link = new CompletableFuture<>();
        String token = UUID.randomUUID().toString();
        server.awaitInvite(token, link::complete);
        String url = "http://localhost:" + server.getWebPort() + "/#bridge=" + token;
        Thread.ofVirtual().name("Remote invite").start(() -> prepare(url, link));
    }

    private void prepare(String url, CompletableFuture<String> link) {
        try {
            HiddenBrowser.Page opened = browser.open(url);
            if (!keep(opened)) return;
            String found = link.get(SECONDS_TO_OPEN, TimeUnit.SECONDS);
            if (found.isEmpty()) fail("Il collegamento con le altre reti non è riuscito. Controlla la connessione a Internet.");
            else if (!isOnline.test(found)) fail("La pagina pubblica del gioco non è raggiungibile: per ora si entra solo dalla stessa Wi-Fi.");
            else change(new InviteState(found, null));
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        } catch (Exception ex) {
            LOGGER.log(Level.FINE, "No remote invite", ex);
            fail("Il codice non si è creato da solo.");
        }
    }

    /**
     * @return false if the program has been closed in the meantime.
     */
    private synchronized boolean keep(HiddenBrowser.Page opened) {
        if (state != null) {
            page = opened;
            return true;
        }
        opened.close();
        return false;
    }

    private synchronized void fail(String problem) {
        if (state == null) return;
        closePage();
        change(new InviteState(null, problem));
    }

    private synchronized void change(InviteState next) {
        state = next;
        onChange.accept(next);
    }

    private void closePage() {
        if (page != null) page.close();
        page = null;
    }

    synchronized void close() {
        onChange = _ -> {
        };
        state = null;
        closePage();
    }

    /**
     * The secret of the room stays after the #, which is never sent.
     */
    static boolean answers(String link) {
        try (HttpClient client = HttpClient.newBuilder().connectTimeout(TIME_TO_ANSWER).build()) {
            HttpRequest request = HttpRequest.newBuilder(URI.create(link.replaceFirst("#.*", ""))).timeout(TIME_TO_ANSWER).build();
            return client.send(request, HttpResponse.BodyHandlers.discarding()).statusCode() == 200;
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "The public page does not answer", ex);
            return false;
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
            return false;
        }
    }
}
