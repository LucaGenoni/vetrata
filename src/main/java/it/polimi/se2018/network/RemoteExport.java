package it.polimi.se2018.network;

import java.io.ObjectInputFilter;
import java.rmi.Remote;
import java.rmi.RemoteException;
import java.rmi.server.UnicastRemoteObject;

/**
 * Publishes the RMI objects. Their references carry an address of this computer, that Java takes from a property of the
 * whole program at each export.
 */
public final class RemoteExport {
    private static final String HOSTNAME_PROPERTY = "java.rmi.server.hostname";
    // written by who started the program, it wins over the address found by the program
    private static final String FORCED_HOST = System.getProperty(HOSTNAME_PROPERTY);

    private RemoteExport() {
    }

    /**
     * @param host address of this computer that the others will call.
     * @return the reference to send to the others.
     */
    public static synchronized Remote export(Remote object, String host, int port, ObjectInputFilter filter)
            throws RemoteException {
        System.setProperty(HOSTNAME_PROPERTY, FORCED_HOST == null ? host : FORCED_HOST);
        return UnicastRemoteObject.exportObject(object, port, filter);
    }
}
