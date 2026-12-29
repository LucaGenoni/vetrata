package it.polimi.se2018.network.client;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.StartPlayerTurn;
import it.polimi.se2018.list_event.event_received_by_server.ServerKeepAlive;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.AskLogin;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.ConnectionDown;
import it.polimi.se2018.view.UIInterface;

import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.ScheduledExecutorService;
import java.io.IOException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Connection of a view with the server. The life of the connection is here, how the events travel is in the subclasses.
 * The view is told once, with a {@link ConnectionDown}, when the connection ends.
 *
 * @author DavideMammarella
 */
public abstract class AbstractClient {
    protected static final int CONNECT_TIMEOUT = 5000;
    private static final int KEEP_ALIVE_SECONDS = 5;
    private static final Logger LOGGER = Logger.getLogger(AbstractClient.class.getName());

    protected final String ipHost;
    protected final int port;
    private final UIInterface view;
    // the thread that keeps the current connection, null when there is no connection
    private final AtomicReference<Thread> listener = new AtomicReference<>();
    // one thread, so that the events leave in order and the view never waits for the network
    private volatile ScheduledExecutorService sender;
    private volatile int turn;

    protected AbstractClient(String ipHost, int port, UIInterface view) {
        this.ipHost = ipHost;
        this.port = port;
        this.view = view;
    }

    protected abstract void openConnection() throws IOException;

    /**
     * Blocks until the connection falls, then throws.
     */
    protected abstract void listen() throws IOException, InterruptedException;

    protected abstract void deliver(EventServer event) throws IOException;

    /**
     * Frees the resources, even if the connection was opened only in part.
     */
    protected abstract void closeConnection();

    /**
     * @return true if there is no connection with the server.
     */
    public boolean isDown() {
        return listener.get() == null;
    }

    /**
     * Connects and asks the view for the login. It does nothing if already connected.
     */
    public synchronized void connectToServer() {
        if (!isDown()) return;
        try {
            openConnection();
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "Connection refused", ex);
            closeConnection();
            sendEventToUIInterface(new ConnectionDown(
                    "Non è stato possibile contattare il server. Controlla IP e porta.", false));
            return;
        }
        turn = 0;
        sender = new ScheduledThreadPoolExecutor(1, Thread.ofVirtual().name("Network sender").factory(),
                new ThreadPoolExecutor.DiscardPolicy());
        // not a daemon: it keeps the program alive while the player waits
        Thread connection = Thread.ofPlatform().name("Network listener").unstarted(this::keepConnection);
        listener.set(connection);
        connection.start();
        sender.scheduleWithFixedDelay(() -> sendEventToController(new ServerKeepAlive()),
                KEEP_ALIVE_SECONDS, KEEP_ALIVE_SECONDS, TimeUnit.SECONDS);
        sendEventToUIInterface(new AskLogin());
    }

    private void keepConnection() {
        try {
            listen();
        } catch (IOException | ClassCastException ex) {
            connectionLost(Thread.currentThread(), ex);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    /**
     * Sends the event to the server without waiting. Without a connection the event is dropped.
     */
    public void sendEventToController(EventServer event) {
        Thread connection = listener.get();
        if (connection == null) return;
        if (event instanceof EventController move) move.setTurn(turn);
        sender.execute(() -> {
            try {
                deliver(event);
            } catch (IOException ex) {
                connectionLost(connection, ex);
            }
        });
    }

    public void shutDownClient() {
        String message = close(listener.get())
                ? "Sei stato scollegato come richiesto." : "Eri già scollegato dal server.";
        sendEventToUIInterface(new ConnectionDown(message, true));
    }

    private void connectionLost(Thread connection, Exception cause) {
        if (!close(connection)) return;
        LOGGER.log(Level.FINE, "Connection lost", cause);
        sendEventToUIInterface(new ConnectionDown("La connessione con il server è caduta.", false));
    }

    /**
     * @return false if that connection was already closed.
     */
    private boolean close(Thread connection) {
        if (connection == null || !listener.compareAndSet(connection, null)) return false;
        sender.shutdownNow();
        closeConnection();
        if (connection != Thread.currentThread()) connection.interrupt();
        return true;
    }

    /**
     * Shows the event in the calling thread, so the events keep the order of the server.
     */
    public void sendEventToUIInterface(EventClient event) {
        if (event instanceof StartPlayerTurn start) turn = start.getTurn();
        try {
            view.showEventView(event);
        } catch (RuntimeException ex) {
            // an error of the view must not close the connection
            LOGGER.log(Level.SEVERE, ex, () -> "The view failed on " + event.getClass().getSimpleName());
        }
    }
}
