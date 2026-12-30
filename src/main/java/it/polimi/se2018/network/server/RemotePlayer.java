package it.polimi.se2018.network.server;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.ServerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGame;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGameVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LuckAnswer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.StartRequest;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.network.server.room.GameRoom;

import java.io.IOException;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * A client seen from the server: one object for each connection, so the connection says who is the player.
 * The events for the client wait in a queue emptied by its own thread: who sends them never waits for the network.
 *
 * @author DavideMammarella
 */
public abstract class RemotePlayer implements ServerVisitor, EventPreGameVisitor {
    private static final Logger LOGGER = Logger.getLogger(RemotePlayer.class.getName());
    private static final int MAX_WAITING_EVENTS = 1000;
    private static final long CHECK_INTERVAL_SECONDS = 5;
    private static final Duration TIME_TO_ENTER = Duration.ofMinutes(3);

    private final PrincipalServer server;
    private final BlockingQueue<EventClient> waitingEvents = new LinkedBlockingQueue<>(MAX_WAITING_EVENTS);
    private final AtomicBoolean online = new AtomicBoolean(true);
    private final Thread sender = Thread.ofVirtual().name("Player sender").unstarted(this::sendWaitingEvents);
    private final long opened = System.nanoTime();
    private volatile String nickname;
    private volatile GameRoom room;

    protected RemotePlayer(PrincipalServer server) {
        this.server = server;
    }

    /**
     * Sends the event to the client, in the thread of this player.
     */
    protected abstract void deliver(EventClient event) throws IOException;

    /**
     * Called after the last of the events that were waiting, in the thread of this player.
     */
    protected void flush() throws IOException {
        // the events have already left one by one
    }

    /**
     * Called at intervals when there is nothing to send, throws if the client is gone.
     */
    protected abstract void checkConnection() throws IOException;

    protected abstract void closeConnection();

    /**
     * To be called once, when the connection is ready.
     */
    protected void startSending() {
        sender.start();
    }

    public String getNickname() {
        return nickname;
    }

    public void setNickname(String nickname) {
        this.nickname = nickname;
    }

    /**
     * @return the room where the player waits or plays, null if there is none.
     */
    public GameRoom getRoom() {
        return room;
    }

    public void setRoom(GameRoom room) {
        this.room = room;
    }

    public boolean isOnline() {
        return online.get();
    }

    /**
     * @return true for a connection that takes a place without ever giving a name.
     */
    protected boolean isTooLateToEnter() {
        return nickname == null && System.nanoTime() - opened > TIME_TO_ENTER.toNanos();
    }

    //------------------------------------------------------------------------------------------------------------------
    // PLACE IN THE GAME
    //------------------------------------------------------------------------------------------------------------------

    /**
     * @return true if this connection can prove to be of the same person as the other, even if the other seems alive.
     */
    protected boolean isSamePlayer(RemotePlayer other) {
        return false;
    }

    /**
     * @return true if, when this connection falls, its place can be taken by who gives the same name.
     */
    protected boolean isPlaceOpen() {
        return true;
    }

    /**
     * Leaves the place to a new connection of the same player.
     */
    protected void giveWay() {
        disconnect();
    }

    //------------------------------------------------------------------------------------------------------------------
    // FROM THE SERVER TO THE CLIENT
    //------------------------------------------------------------------------------------------------------------------

    /**
     * Puts the event in the queue and returns at once. Without a connection the event is dropped.
     * The event leaves later, so it must not change after this call.
     */
    public void sendEventToView(EventClient event) {
        if (!isOnline()) return;
        if (!waitingEvents.offer(event)) {
            LOGGER.log(Level.WARNING, "{0} is too slow, connection closed", nickname);
            disconnect();
        }
    }

    private void sendWaitingEvents() {
        try {
            while (isOnline()) {
                EventClient event = waitingEvents.poll(CHECK_INTERVAL_SECONDS, TimeUnit.SECONDS);
                if (event == null) checkConnection();
                else {
                    deliver(event);
                    if (waitingEvents.isEmpty()) flush();
                }
            }
        } catch (IOException | RuntimeException ex) {
            // with RMI the errors of the client arrive here too
            LOGGER.log(Level.FINE, "Sending failed", ex);
            disconnect();
        } catch (InterruptedException _) {
            // interrupted by disconnect
        }
    }

    /**
     * Closes the connection and tells the server, which is told in another thread because the caller can hold the lock
     * of a game.
     */
    public void disconnect() {
        if (!online.compareAndSet(true, false)) return;
        closeConnection();
        sender.interrupt();
        Thread.startVirtualThread(() -> server.disconnected(this));
    }

    //------------------------------------------------------------------------------------------------------------------
    // FROM THE CLIENT TO THE SERVER
    //------------------------------------------------------------------------------------------------------------------

    protected void receive(EventServer event) {
        if (event != null && isOnline()) event.acceptGeneric(this);
    }

    @Override
    public void visit(EventPreGame event) {
        event.acceptPreGame(this);
    }

    @Override
    public void visit(StartRequest event) {
        GameRoom joined = getRoom();
        if (joined != null) joined.startNow(this);
    }

    @Override
    public void visit(LuckAnswer event) {
        GameRoom joined = getRoom();
        if (joined != null) joined.addNumber(this, event.getNumber());
    }

    @Override
    public void visit(LoginRequest event) {
        server.login(this, event.getNickname());
    }

    @Override
    public void visit(EventController event) {
        GameRoom current = room;
        if (current != null) current.sendEventToGameRoom(this, event);
    }
}
