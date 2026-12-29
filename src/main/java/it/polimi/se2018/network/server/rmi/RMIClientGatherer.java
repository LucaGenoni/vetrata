package it.polimi.se2018.network.server.rmi;

import it.polimi.se2018.network.client.rmi.RMIClientInterface;
import it.polimi.se2018.network.server.PrincipalServer;

import java.rmi.RemoteException;

/**
 * Opens a session for each RMI client.
 *
 * @author DavideMammarella
 * @author Luca Genoni
 */
class RMIClientGatherer implements RMIServerInterfaceSeenByClient {
    private final PrincipalServer server;
    private final String host;
    private final int port;

    RMIClientGatherer(PrincipalServer server, String host, int port) {
        this.server = server;
        this.host = host;
        this.port = port;
    }

    @Override
    public RMISession connect(RMIClientInterface client) throws RemoteException {
        if (client == null) throw new RemoteException("Missing reference to the client");
        RMIPlayer player = new RMIPlayer(client, server);
        server.connected(player);
        try {
            return player.open(host, port);
        } catch (RemoteException ex) {
            player.disconnect();
            throw ex;
        }
    }
}
