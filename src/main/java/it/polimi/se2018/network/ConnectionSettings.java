package it.polimi.se2018.network;

import java.util.Properties;

/**
 * A server does not open the entrances with a negative port.
 *
 * @param address       server called when the player writes none.
 * @param publicAddress address of the server for the others, empty if it is the one of the network card.
 * @param webPort       first of the ports tried for the web page.
 * @param discoveryPort first of the UDP ports where the servers answer to who looks for them.
 * @param connectionsPerAddress most connections open at the same time from one address.
 */
public record ConnectionSettings(String address, String publicAddress, int rmiPort, int socketPort, int webPort, int discoveryPort,
                                 int connectionsPerAddress) {
    private static final int CLOSED = -1;
    private static final int LAST_PORT = 65535;
    private static final int MAX_CONNECTIONS = 10_000;


    public static ConnectionSettings load() {
        Properties properties = Settings.load("configurations/connection_configuration.properties");
        return new ConnectionSettings(properties.getProperty("SERVER_ADDRESS"), Settings.host(properties, "PUBLIC_ADDRESS"),
                port(properties, "RMI_PORT"), port(properties, "SOCKET_PORT"), port(properties, "WEB_PORT"),
                port(properties, "DISCOVERY_PORT"),
                Settings.number(properties, "CONNECTIONS_PER_ADDRESS", 1, MAX_CONNECTIONS));
    }

    private static int port(Properties properties, String name) {
        return Settings.number(properties, name, CLOSED, LAST_PORT);
    }

    /**
     * @return the address that a server on this computer gives to the others.
     */
    public String ownAddress() {
        return publicAddress.isBlank() ? LocalNetwork.address().getHostAddress() : publicAddress;
    }
}
