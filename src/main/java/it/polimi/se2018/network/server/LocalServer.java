package it.polimi.se2018.network.server;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.network.LocalNetwork;
import it.polimi.se2018.network.discovery.DiscoveryResponder;
import it.polimi.se2018.network.server.rmi.RMIServer;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.network.server.socket.SocketServer;
import it.polimi.se2018.network.server.web.WebServer;

import java.io.IOException;
import java.util.function.Consumer;
import java.util.function.IntFunction;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The server of this computer with all its entrances: sockets, RMI, the web page, and the answers to who looks for it.
 *
 * @author Luca Genoni
 */
public class LocalServer implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(LocalServer.class.getName());
    /** A taken port is replaced by one of the next, so two servers can share a computer. */
    static final int AUTOMATIC_PORTS = 10;

    private final Server server;
    private final String address;
    private final String name = LocalNetwork.computerName();
    private int rmiPort;
    private int socketPort;
    private WebServer web;
    private DiscoveryResponder discovery;

    /**
     * @param address address of this computer for the others.
     */
    LocalServer(RoomSettings rooms, String address) {
        server = new Server(rooms);
        this.address = address;
    }

    /**
     * Starts all that can be started. Only the sockets can't be missing.
     */
    public static LocalServer start(ConnectionSettings settings, RoomSettings rooms) throws ServerStartException {
        LocalServer local = new LocalServer(rooms, settings.ownAddress());
        try {
            local.startSocket(settings.socketPort(), AUTOMATIC_PORTS);
        } catch (ServerStartException ex) {
            local.close();
            throw ex;
        }
        try {
            local.startRmi(settings.rmiPort(), AUTOMATIC_PORTS);
        } catch (ServerStartException ex) {
            LOGGER.log(Level.WARNING, "Without RMI", ex);
        }
        try {
            local.startWeb(settings.webPort(), AUTOMATIC_PORTS);
        } catch (ServerStartException ex) {
            LOGGER.log(Level.WARNING, "Without the web page", ex);
        }
        local.announce(settings.discoveryPort());
        return local;
    }

    void startRmi(int firstPort, int attempts) throws ServerStartException {
        if (firstPort < 0) return;
        rmiPort = open(port -> new RMIServer(server, address, port), firstPort, attempts).port;
    }

    void startSocket(int firstPort, int attempts) throws ServerStartException {
        if (firstPort < 0) return;
        socketPort = open(port -> new SocketServer(server, port), firstPort, attempts).getLocalPort();
    }

    void startWeb(int firstPort, int attempts) throws ServerStartException {
        if (firstPort < 0) return;
        web = open(port -> new WebServer(server, port, name, address), firstPort, attempts);
    }

    private <S extends AbstractServer> S open(IntFunction<S> newEntrance, int firstPort, int attempts)
            throws ServerStartException {
        for (int port = firstPort; ; port++) {
            S entrance = newEntrance.apply(port);
            try {
                server.start(entrance);
                return entrance;
            } catch (ServerStartException ex) {
                if (port - firstPort >= attempts - 1) throw ex;
            }
        }
    }

    /**
     * From now on the server is in the lists of who looks for it.
     *
     * @return false if it is not possible.
     */
    boolean announce(int firstPort) {
        if (firstPort < 0) return false;
        try {
            discovery = new DiscoveryResponder(firstPort, name, socketPort, rmiPort, server::getWaitingPlayers);
            return true;
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "Not in the lists", ex);
            return false;
        }
    }

    public String getName() {
        return name;
    }

    public String getAddress() {
        return address;
    }

    /**
     * @return 0 if there is no RMI.
     */
    public int getRmiPort() {
        return rmiPort;
    }

    /**
     * @return 0 if there are no sockets.
     */
    public int getSocketPort() {
        return socketPort;
    }

    /**
     * @return 0 if there is no web page.
     */
    public int getWebPort() {
        return web == null ? 0 : web.getLocalPort();
    }

    /**
     * @return the web page for the phones of the same network, null if they can't reach it.
     */
    public String getPhoneUrl() {
        return web == null || address.startsWith("127.") ? null : web.getUrl();
    }

    /**
     * @param token    secret of the page that prepares the invitation.
     * @param listener receives its link, or an empty text if it is not possible.
     */
    public void awaitInvite(String token, Consumer<String> listener) {
        web.awaitInvite(token, listener);
    }

    /**
     * @return true if someone waits or plays.
     */
    public boolean hasPlayers() {
        return server.hasPlayers();
    }

    @Override
    public void close() {
        if (discovery != null) discovery.close();
        server.stopServer();
    }
}
