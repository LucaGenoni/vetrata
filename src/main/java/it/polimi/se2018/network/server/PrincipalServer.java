package it.polimi.se2018.network.server;

import it.polimi.se2018.network.server.room.GameRoom;

/**
 * What the connections and the rooms need from the server.
 *
 * @author DavideMammarella
 */
public interface PrincipalServer {

    /**
     * A client opened a connection, it has no name yet.
     */
    void connected(RemotePlayer player);

    void login(RemotePlayer player, String nickname);

    /**
     * The connection of the client is closed. Calling it twice has no effect.
     */
    void disconnected(RemotePlayer player);

    /**
     * Frees the players of a finished game, who can log in again.
     */
    void endGame(GameRoom room);
}
