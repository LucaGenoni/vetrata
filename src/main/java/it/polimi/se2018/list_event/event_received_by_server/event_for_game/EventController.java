package it.polimi.se2018.list_event.event_received_by_server.event_for_game;

import it.polimi.se2018.list_event.event_received_by_server.EventServer;
import it.polimi.se2018.list_event.event_received_by_server.ServerVisitor;

/**
 * Abstract class for the EventController in a game, implements Serializable.
 * Every EventController is produced by a player.
 * (and belong to a specific game board if multiple game board)
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public abstract class EventController extends EventServer {
    private int playerId;
    private int idGame;
    private int turn;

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

    /**
     * @return the turn in which the player made the move, 0 if unknown.
     */
    public int getTurn() {
        return turn;
    }

    public void setTurn(int turn) {
        this.turn = turn;
    }

    @Override
    public void acceptGeneric(ServerVisitor viewVisitor) {
        viewVisitor.visit(this);
    }

    public abstract void acceptInGame(ControllerVisitor visitor);
}
