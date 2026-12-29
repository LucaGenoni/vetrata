package it.polimi.se2018.network.server;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;

/**
 * Entrance of the server for the clients of one protocol.
 *
 * @author DavideMammarella
 * @author Luca Genoni
 */
public abstract class AbstractServer {
    protected final PrincipalServer server;
    protected final int port;

    protected AbstractServer(PrincipalServer server, int port) {
        this.server = server;
        this.port = port;
    }

    public abstract void startServer() throws ServerStartException;

    /**
     * Stops accepting clients. The clients already connected are closed by the {@link PrincipalServer}.
     */
    public abstract void stopServer();
}
