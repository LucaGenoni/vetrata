package it.polimi.se2018.network.client.rmi;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.network.EventFilter;
import it.polimi.se2018.network.RemoteExport;
import it.polimi.se2018.network.client.AbstractClient;
import it.polimi.se2018.network.server.rmi.RMIServer;
import it.polimi.se2018.network.server.rmi.RMIServerInterfaceSeenByClient;
import it.polimi.se2018.network.server.rmi.RMISession;
import it.polimi.se2018.view.UIInterface;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.rmi.NoSuchObjectException;
import java.rmi.NotBoundException;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.server.UnicastRemoteObject;

/**
 * Client that calls the server with RMI and exports a {@link RemoteClientReceiver} to be called back.
 *
 * @author DavideMammarella
 */
public class RMIClient extends AbstractClient {
    private static final long PING_INTERVAL = 2000;

    private RemoteClientReceiver receiver;
    private RMISession session;

    public RMIClient(String serverIpAddress, int serverPort, UIInterface view) {
        super(serverIpAddress, serverPort, view);
    }

    @Override
    protected void openConnection() throws IOException {
        EventFilter.protectProgram();
        receiver = null;
        session = null;
        String callbackAddress = findCallbackAddress();
        RMIServerInterfaceSeenByClient server;
        try {
            server = (RMIServerInterfaceSeenByClient)
                    LocateRegistry.getRegistry(ipHost, port).lookup(RMIServer.SERVICE_NAME);
        } catch (NotBoundException | ClassCastException ex) {
            throw new IOException(ex);
        }
        receiver = new RemoteClientReceiver(this);
        RMIClientInterface reference =
                (RMIClientInterface) RemoteExport.export(receiver, callbackAddress, 0, EventFilter.FROM_SERVER);
        session = server.connect(reference);
    }

    /**
     * The server calls back the address written in the remote reference. By default Java writes the first address of
     * the computer, which can be one that the server does not reach. It changes with the server: the loopback address
     * is good only for a server on this computer.
     */
    private String findCallbackAddress() throws IOException {
        try (Socket probe = new Socket()) {
            probe.connect(new InetSocketAddress(ipHost, port), CONNECT_TIMEOUT);
            return probe.getLocalAddress().getHostAddress();
        }
    }

    /**
     * RMI does not say when the server falls, so the client asks it at regular intervals.
     */
    @Override
    protected void listen() throws IOException, InterruptedException {
        while (true) {
            Thread.sleep(PING_INTERVAL);
            session.ping();
        }
    }

    @Override
    protected void deliver(EventServer event) throws IOException {
        session.sendEventToServer(event);
    }

    @Override
    protected void closeConnection() {
        if (receiver != null) unexportReceiver();
        // the view does not wait for the server, which notices the absence even without this call
        RMISession closing = session;
        if (closing != null) Thread.startVirtualThread(() -> leave(closing));
    }

    private void unexportReceiver() {
        try {
            UnicastRemoteObject.unexportObject(receiver, true);
        } catch (NoSuchObjectException _) {
            // the export had failed
        }
    }

    private static void leave(RMISession session) {
        try {
            session.disconnect();
        } catch (RemoteException _) {
            // the server is gone
        }
    }
}
