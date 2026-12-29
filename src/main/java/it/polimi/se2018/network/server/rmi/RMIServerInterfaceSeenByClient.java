package it.polimi.se2018.network.server.rmi;

import it.polimi.se2018.network.client.rmi.RMIClientInterface;

import java.rmi.Remote;
import java.rmi.RemoteException;

/**
 * The object published in the registry.
 *
 * @author DavideMammarella
 */
public interface RMIServerInterfaceSeenByClient extends Remote {

    /**
     * @param client reference to call the client back.
     * @return the session reserved to this client, the login passes from there.
     */
    RMISession connect(RMIClientInterface client) throws RemoteException;
}
