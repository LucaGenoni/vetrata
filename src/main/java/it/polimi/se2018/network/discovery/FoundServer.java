package it.polimi.se2018.network.discovery;

import java.net.InetAddress;

/**
 * Server that answered to the search.
 *
 * @param address        where the answer came from, the loopback address if it is this computer.
 * @param name           name of its computer.
 * @param socketPort     0 if it does not accept sockets.
 * @param rmiPort        0 if it does not accept RMI.
 * @param waitingPlayers players in the room that is not started yet.
 */
public record FoundServer(InetAddress address, String name, int socketPort, int rmiPort, int waitingPlayers) {

    public String host() {
        return address.getHostAddress();
    }

    public boolean isThisComputer() {
        return address.isLoopbackAddress();
    }

    /**
     * @return 1 for the socket, 0 for RMI. The socket is better: with RMI the server must also be able to call the
     * computer of the player.
     */
    public int protocol() {
        return socketPort > 0 ? 1 : 0;
    }

    /**
     * @return the port of the {@link #protocol()}.
     */
    public int port() {
        return socketPort > 0 ? socketPort : rmiPort;
    }

    public boolean isSameServer(FoundServer other) {
        return address.equals(other.address) && port() == other.port();
    }
}
