package it.polimi.se2018.network.server.rmi;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.network.EventFilter;
import it.polimi.se2018.network.RemoteExport;
import it.polimi.se2018.network.client.rmi.RMIClientInterface;
import it.polimi.se2018.network.server.PrincipalServer;
import it.polimi.se2018.network.server.RemotePlayer;

import java.rmi.NoSuchObjectException;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;

/**
 * Player connected with RMI.
 *
 * @author DavideMammarella
 */
public class RMIPlayer extends RemotePlayer implements RMISession {
    private final RMIClientInterface client;

    RMIPlayer(RMIClientInterface client, PrincipalServer server) {
        super(server);
        this.client = client;
    }

    RMISession open(String host, int port) throws RemoteException {
        RMISession session = (RMISession) RemoteExport.export(this, host, port, EventFilter.FROM_CLIENT);
        startSending();
        // the server can have been stopped before the export
        if (!isOnline()) closeConnection();
        return session;
    }

    @Override
    public void sendEventToServer(EventServer event) {
        receive(event);
    }

    @Override
    public void ping() {
        // answering is enough
    }

    @Override
    protected void deliver(EventClient event) throws RemoteException {
        client.notifyTheClient(event);
    }

    @Override
    protected void checkConnection() throws RemoteException {
        client.ping();
    }

    @Override
    protected void closeConnection() {
        try {
            UnicastRemoteObject.unexportObject(this, true);
        } catch (NoSuchObjectException _) {
            // already closed
        }
    }
}
