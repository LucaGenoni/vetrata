package it.polimi.se2018.view.gui;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.ConnectionDown;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.view.UIInterface;
import javafx.application.Platform;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * One connection to the server, seen by the scene.
 * What comes from the network is handed over on the JavaFX thread, in order. The client is used from a thread of its
 * own, also in order, because connecting to a server that does not answer takes time.
 * After {@link #close()} nothing arrives any more, not even what was already on its way.
 */
class ServerConnection implements UIInterface {

    /**
     * How a client is made: see {@link it.polimi.se2018.network.client.ClientFactory#createClient}.
     */
    interface ClientMaker {
        AbstractClient create(UIInterface view, String ip, int port, int rmi0socket1);
    }

    private static final int SECONDS_TO_LEAVE = 2;

    private final ExecutorService network = Executors.newSingleThreadExecutor(
            Thread.ofPlatform().name("Gui to network").daemon().factory());
    private final Consumer<EventClient> receiver;
    private AbstractClient client; //only for the thread of the network
    private volatile boolean closed;

    /**
     * @param receiver called on the JavaFX thread.
     */
    ServerConnection(Consumer<EventClient> receiver) {
        this.receiver = receiver;
    }

    void open(ClientMaker maker, String ip, int port, int rmi0socket1) {
        network.execute(() -> {
            try {
                client = maker.create(this, ip, port, rmi0socket1);
                client.connectToServer();
            } catch (RuntimeException _) {
                showEventView(new ConnectionDown("Non è stato possibile collegarsi al server.", false));
            }
        });
    }

    @Override
    public void showEventView(EventClient event) {
        Platform.runLater(() -> {
            if (!closed) receiver.accept(event);
        });
    }

    public void sendEventToNetwork(EventController event) {
        send(event);
    }

    void send(EventServer event) {
        if (!closed) network.execute(() -> client.sendEventToController(event));
    }

    /**
     * Leaves the server, even if the connection was still being opened.
     */
    void close() {
        if (closed) return;
        closed = true;
        network.execute(() -> {
            if (client != null && !client.isDown()) client.shutDownClient();
        });
        network.shutdown();
    }

    /**
     * Closes the connection and waits for the last events to leave, for a moment.
     */
    void closeAndWait() {
        close();
        try {
            network.awaitTermination(SECONDS_TO_LEAVE, TimeUnit.SECONDS);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }
}
