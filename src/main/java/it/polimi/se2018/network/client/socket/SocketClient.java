package it.polimi.se2018.network.client.socket;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_view.ClientKeepAlive;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.network.EventFilter;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.view.UIInterface;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;

/**
 * Client that exchanges the events as serialized objects on a socket.
 *
 * @author DavideMammarella
 */
public class SocketClient extends AbstractClient {
    // the server is never silent for so long, it sends a signal every few seconds
    private static final int SILENCE_TIMEOUT = 15_000;

    private Socket socket;
    private ObjectInputStream input;
    private ObjectOutputStream output;

    public SocketClient(String ipHost, int port, UIInterface view) {
        super(ipHost, port, view);
    }

    @Override
    protected void openConnection() throws IOException {
        socket = new Socket();
        socket.connect(new InetSocketAddress(ipHost, port), CONNECT_TIMEOUT);
        socket.setTcpNoDelay(true);
        socket.setKeepAlive(true);
        output = new ObjectOutputStream(socket.getOutputStream());
        output.flush();
        // who does not send the header of the stream in time is not the server of the game
        socket.setSoTimeout(CONNECT_TIMEOUT);
        input = new ObjectInputStream(socket.getInputStream());
        input.setObjectInputFilter(EventFilter.FROM_SERVER);
        socket.setSoTimeout(SILENCE_TIMEOUT);
    }

    @Override
    protected void listen() throws IOException {
        while (true) {
            try {
                EventClient event = (EventClient) input.readObject();
                if (!(event instanceof ClientKeepAlive)) sendEventToUIInterface(event);
            } catch (ClassNotFoundException ex) {
                throw new IOException(ex);
            }
        }
    }

    @Override
    protected void deliver(EventServer event) throws IOException {
        output.writeObject(event);
        output.reset();
        output.flush();
    }

    @Override
    protected void closeConnection() {
        try {
            socket.close();
        } catch (IOException _) {
            // nothing else to free
        }
    }
}
