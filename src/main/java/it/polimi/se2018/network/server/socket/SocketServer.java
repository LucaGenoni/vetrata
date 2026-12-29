package it.polimi.se2018.network.server.socket;

import it.polimi.se2018.network.server.PrincipalServer;
import it.polimi.se2018.network.server.TcpServer;

import java.net.Socket;

/**
 * Accepts the clients that use the socket.
 *
 * @author DavideMammarella
 */
public class SocketServer extends TcpServer {

    /**
     * @param port port to open, 0 to take a free one.
     */
    public SocketServer(PrincipalServer server, int port) {
        super(server, port);
    }

    @Override
    protected void serve(Socket socket) {
        new SocketPlayer(socket, server).run();
    }
}
