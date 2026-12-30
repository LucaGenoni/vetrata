package it.polimi.se2018.network;

import it.polimi.se2018.fair.Luck;
import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LuckAnswer;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LuckRequest;
import it.polimi.se2018.network.server.RemotePlayer;
import it.polimi.se2018.network.server.Server;

import java.util.concurrent.CountDownLatch;

/**
 * Player without a network.
 */
class FakePlayer extends RemotePlayer {
    final EventLog received = new EventLog();
    private final CountDownLatch released;

    FakePlayer(Server server) {
        this(server, new CountDownLatch(0));
    }

    /**
     * @param released the client reads nothing until this latch is open.
     */
    FakePlayer(Server server, CountDownLatch released) {
        super(server);
        this.released = released;
        server.connected(this);
        startSending();
    }

    void send(EventServer event) {
        receive(event);
    }

    @Override
    protected void deliver(EventClient event) {
        try {
            released.await();
        } catch (InterruptedException ex) {
            throw new IllegalStateException(ex);
        }
        received.add(event);
        if (event instanceof LuckRequest) send(new LuckAnswer(Luck.newNumber()));
    }

    @Override
    protected void checkConnection() {
        // always reachable
    }

    @Override
    protected void closeConnection() {
        // nothing to close
    }
}
