package it.polimi.se2018.network.server.rmi;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.network.EventFilter;
import it.polimi.se2018.network.RemoteExport;
import it.polimi.se2018.network.server.AbstractServer;
import it.polimi.se2018.network.server.PrincipalServer;

import java.rmi.NoSuchObjectException;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.registry.LocateRegistry;
import java.rmi.registry.Registry;
import java.rmi.server.UnicastRemoteObject;

/**
 * Accepts the clients that use RMI. The registry and the remote objects share the same port.
 *
 * @author DavideMammarella
 */
public class RMIServer extends AbstractServer {
    public static final String SERVICE_NAME = "MyServer";
    private static final int MAX_CONNECTIONS = 200;
    private static final int RESPONSE_TIMEOUT = 15_000;

    private final String host;
    private Registry registry;
    private RMIClientGatherer clientGatherer;

    /**
     * @param host address of this computer, the one that the clients will call.
     */
    public RMIServer(PrincipalServer server, String host, int port) {
        super(server, port);
        this.host = host;
    }

    @Override
    public void startServer() throws ServerStartException {
        EventFilter.protectProgram();
        System.setProperty("sun.rmi.transport.tcp.maxConnectionThreads", String.valueOf(MAX_CONNECTIONS));
        // a client that never answers must not keep a thread forever
        System.setProperty("sun.rmi.transport.tcp.responseTimeout", String.valueOf(RESPONSE_TIMEOUT));
        try {
            registry = LocateRegistry.createRegistry(port);
            clientGatherer = new RMIClientGatherer(server, host, port);
            registry.rebind(SERVICE_NAME,
                    RemoteExport.export(clientGatherer, host, port, EventFilter.CLIENT_REFERENCE));
        } catch (RemoteException ex) {
            stopServer();
            throw new ServerStartException(ex);
        }
    }

    @Override
    public void stopServer() {
        unexport(clientGatherer);
        unexport(registry);
    }

    private static void unexport(Remote object) {
        if (object == null) return;
        try {
            UnicastRemoteObject.unexportObject(object, true);
        } catch (NoSuchObjectException _) {
            // already closed
        }
    }
}
