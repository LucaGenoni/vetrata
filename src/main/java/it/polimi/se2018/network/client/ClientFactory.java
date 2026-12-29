package it.polimi.se2018.network.client;

import it.polimi.se2018.network.client.rmi.RMIClient;
import it.polimi.se2018.network.client.socket.SocketClient;
import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.view.UIInterface;


/**
 * Creates the client for the chosen protocol.
 *
 * @author DavideMammarella
 * @author Luca Genoni
 */
public class ClientFactory {
    private final ConnectionSettings settings = ConnectionSettings.load();

    /**
     * @param serverIpAddress address of the server; null, empty or "0" for the default one.
     * @param port            port of the server, 0 for the default one.
     * @param rmi0socket1     0 for RMI, 1 for the socket.
     * @return the client, not yet connected.
     */
    public AbstractClient createClient(UIInterface view, String serverIpAddress, int port, int rmi0socket1) {
        String address = isDefaultAddress(serverIpAddress) ? settings.address() : serverIpAddress.strip();
        return switch (rmi0socket1) {
            case 0 -> new RMIClient(address, port == 0 ? settings.rmiPort() : port, view);
            case 1 -> new SocketClient(address, port == 0 ? settings.socketPort() : port, view);
            default -> throw new IllegalArgumentException("Unknown protocol: " + rmi0socket1);
        };
    }

    private static boolean isDefaultAddress(String address) {
        return address == null || address.isBlank() || address.equals("0");
    }

}
