package it.polimi.se2018.view.gui;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.network.server.LocalServer;
import it.polimi.se2018.view.gui.stage.InviteState;

import java.util.function.Consumer;

/**
 * The server inside this program: it starts when the player hosts a game and it is on until the window is closed.
 */
class HostedServer {
    /** The kind of connection from this window to its own server. */
    static final int SOCKET = 1;
    static final String ADDRESS = "127.0.0.1";

    /**
     * How the server is started.
     */
    interface Starter {
        LocalServer start() throws ServerStartException;
    }

    private final Starter starter;
    private final RemoteInvite remote;
    private volatile LocalServer server;
    private boolean closed;

    HostedServer(Starter starter, RemoteInvite remote) {
        this.starter = starter;
        this.remote = remote;
    }

    /**
     * Starts the server, unless it is already on. It takes a moment.
     *
     * @return false if the window has been closed in the meantime.
     */
    synchronized boolean start() throws ServerStartException {
        if (!closed && server == null) server = starter.start();
        return !closed;
    }

    /**
     * @return null if it is not on.
     */
    LocalServer get() {
        return server;
    }

    /**
     * @return true if that is the address of this server and the others can enter from its web page.
     */
    boolean canInviteFrom(String ip, int port, int protocol) {
        LocalServer current = server;
        return current != null && current.getWebPort() > 0 && ip.equals(ADDRESS)
                && port == (protocol == SOCKET ? current.getSocketPort() : current.getRmiPort());
    }

    /**
     * @param listener see {@link RemoteInvite#open}.
     */
    void inviteFromAnotherNetwork(Consumer<InviteState> listener) {
        remote.open(server, listener);
    }

    boolean hasPlayers() {
        LocalServer current = server;
        return current != null && current.hasPlayers();
    }

    synchronized void close() {
        closed = true;
        remote.close();
        if (server != null) server.close();
        server = null;
    }
}
