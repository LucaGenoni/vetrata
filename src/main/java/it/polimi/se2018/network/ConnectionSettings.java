package it.polimi.se2018.network;

import java.util.Properties;

/**
 * A server does not open the entrances with a negative port.
 *
 * @param address       server called when the player writes none.
 * @param publicAddress address of the server for the others, empty if it is the one of the network card.
 * @param webPort       first of the ports tried for the web page.
 * @param discoveryPort first of the UDP ports where the servers answer to who looks for them.
 */
public record ConnectionSettings(String address, String publicAddress, int rmiPort, int socketPort, int webPort, int discoveryPort) {

    public static ConnectionSettings load() {
        Properties properties = Settings.load("configurations/connection_configuration.properties");
        return new ConnectionSettings(properties.getProperty("SERVER_ADDRESS"), properties.getProperty("PUBLIC_ADDRESS"),
                Integer.parseInt(properties.getProperty("RMI_PORT")),
                Integer.parseInt(properties.getProperty("SOCKET_PORT")),
                Integer.parseInt(properties.getProperty("WEB_PORT")),
                Integer.parseInt(properties.getProperty("DISCOVERY_PORT")));
    }

    /**
     * @return the address that a server on this computer gives to the others.
     */
    public String ownAddress() {
        return publicAddress.isBlank() ? LocalNetwork.address().getHostAddress() : publicAddress;
    }
}
