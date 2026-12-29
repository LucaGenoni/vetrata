package it.polimi.se2018.network.server;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;

import java.io.IOException;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entrance on a TCP port, with a virtual thread for each connection.
 *
 * @author DavideMammarella
 */
public abstract class TcpServer extends AbstractServer {
    private static final Logger LOGGER = Logger.getLogger(TcpServer.class.getName());

    private ServerSocket serverSocket;

    /**
     * @param port port to open, 0 to take a free one.
     */
    protected TcpServer(PrincipalServer server, int port) {
        super(server, port);
    }

    /**
     * Follows the connection until its end, in a thread of its own.
     */
    protected abstract void serve(Socket socket);

    @Override
    public void startServer() throws ServerStartException {
        try {
            serverSocket = new ServerSocket(port);
        } catch (IOException ex) {
            throw new ServerStartException(ex);
        }
        Thread.ofPlatform().name(getClass().getSimpleName()).start(this::acceptClients);
    }

    /**
     * @return the port really opened.
     */
    public int getLocalPort() {
        return serverSocket.getLocalPort();
    }

    private void acceptClients() {
        while (!serverSocket.isClosed()) {
            try {
                Socket socket = serverSocket.accept();
                Thread.ofVirtual().name("Client").start(() -> serve(socket));
            } catch (IOException ex) {
                if (!serverSocket.isClosed()) LOGGER.log(Level.WARNING, "Client not accepted", ex);
            }
        }
    }

    @Override
    public void stopServer() {
        try {
            serverSocket.close();
        } catch (IOException ex) {
            LOGGER.log(Level.WARNING, "Server socket not closed", ex);
        }
    }
}
