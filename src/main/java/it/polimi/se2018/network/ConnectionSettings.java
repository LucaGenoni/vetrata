package it.polimi.se2018.network;

import it.polimi.se2018.utils.Resources;

import java.util.Properties;

/**
 * @param address       server called when the player writes none.
 * @param webPort       first of the ports tried for the web page.
 * @param discoveryPort first of the UDP ports where the servers answer to who looks for them.
 */
public record ConnectionSettings(String address, int rmiPort, int socketPort, int webPort, int discoveryPort) {

    public static ConnectionSettings load() {
        Properties properties = Resources.properties("configurations/connection_configuration.properties");
        return new ConnectionSettings(properties.getProperty("SERVER_ADDRESS"),
                Integer.parseInt(properties.getProperty("RMI_PORT")),
                Integer.parseInt(properties.getProperty("SOCKET_PORT")),
                Integer.parseInt(properties.getProperty("WEB_PORT")),
                Integer.parseInt(properties.getProperty("DISCOVERY_PORT")));
    }
}
