package it.polimi.se2018.network.server.rmi;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * What a RMI client can ask to the server after the connection. Each client has its own remote object, with an id
 * impossible to guess, so nobody can speak for another player.
 *
 * @author DavideMammarella
 */
public interface RMISession extends Remote {

    void sendEventToServer(EventServer event) throws RemoteException;

    /**
     * Does nothing: it fails if the server closed the session.
     */
    void ping() throws RemoteException;

    void disconnect() throws RemoteException;
}
