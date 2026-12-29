package it.polimi.se2018.list_event.event_received_by_view;

import java.io.Serializable;

/**
 * An event for a client, produced by the controller, by the model or by the network.
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public abstract class EventClient implements Serializable {
    private int playerId;
    private int idGame;

    public int getPlayerId() {
        return playerId;
    }

    public void setPlayerId(int playerId) {
        this.playerId = playerId;
    }

    public int getIdGame() {
        return idGame;
    }

    public void setIdGame(int idGame) {
        this.idGame = idGame;
    }

    public abstract void acceptGeneric(ViewVisitor visitor);
}
