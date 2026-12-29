package it.polimi.se2018.network.client.rmi;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * What the server can ask to a RMI client.
 *
 * @author DavideMammarella
 */
public interface RMIClientInterface extends Remote {

    void notifyTheClient(EventClient message) throws RemoteException;

    /**
     * Does nothing: it fails if the client is gone.
     */
    void ping() throws RemoteException;
}
