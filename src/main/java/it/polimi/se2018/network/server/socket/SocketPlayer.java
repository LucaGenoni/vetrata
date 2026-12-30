package it.polimi.se2018.network.server.socket;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_view.ClientKeepAlive;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.network.EventFilter;
import it.polimi.se2018.network.server.PrincipalServer;
import it.polimi.se2018.network.server.RemotePlayer;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.Socket;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Player connected with a socket. Its thread reads the events of the client until the connection falls.
 *
 * @author DavideMammarella
 */
public class SocketPlayer extends RemotePlayer implements Runnable {
    private static final Logger LOGGER = Logger.getLogger(SocketPlayer.class.getName());

    private static final int MAX_EVENT_BYTES = 10_000;
    // the client is never silent for so long, it sends a signal every few seconds
    private static final int SILENCE_TIMEOUT = 15_000;

    private final PrincipalServer server;
    private final Socket socket;
    private ObjectOutputStream output;

    SocketPlayer(Socket socket, PrincipalServer server) {
        super(server);
        this.server = server;
        this.socket = socket;
    }

    @Override
    public void run() {
        server.connected(this);
        try {
            socket.setTcpNoDelay(true);
            socket.setSoTimeout(SILENCE_TIMEOUT);
            output = new ObjectOutputStream(socket.getOutputStream());
            output.flush();
            EventInputStream limited = new EventInputStream(socket.getInputStream(), MAX_EVENT_BYTES);
            ObjectInputStream input = new ObjectInputStream(limited);
            input.setObjectInputFilter(EventFilter.FROM_CLIENT);
            startSending();
            while (isOnline() && !isTooLateToEnter()) {
                limited.startEvent();
                receive((EventServer) input.readObject());
            }
        } catch (IOException | ClassNotFoundException | ClassCastException ex) {
            LOGGER.log(Level.FINE, "Socket closed", ex);
        } finally {
            disconnect();
        }
    }

    @Override
    protected void deliver(EventClient event) throws IOException {
        output.writeObject(event);
        output.reset();
        output.flush();
    }

    @Override
    protected void checkConnection() throws IOException {
        deliver(new ClientKeepAlive());
    }

    @Override
    protected void closeConnection() {
        try {
            socket.close();
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "Socket not closed", ex);
        }
    }
}
