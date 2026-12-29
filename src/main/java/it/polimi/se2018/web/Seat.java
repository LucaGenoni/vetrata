package it.polimi.se2018.web;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.UpdateNamePlayers;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import it.polimi.se2018.view.gui.state.StateUpdater;

/**
 * A place of the room, with what its player knows about the game.
 * The game ignores some wrong moves without an answer: every move is between {@link #startMove()} and
 * {@link #endMove()}, so that the player sees again the request of before.
 */
public class Seat extends StateUpdater {
    private static final String NOT_NOW = "Adesso non puoi fare questa mossa.";

    private Request asked = Request.NONE;
    private boolean answered;

    /**
     * @return what a player sees before the game.
     */
    public static GameState lobby(int me, String... names) {
        GameState lobby = new GameState();
        lobby.setMe(me);
        lobby.visit(new UpdateNamePlayers(names));
        return lobby;
    }

    public void setState(GameState state) {
        this.state = state;
    }

    /**
     * An event of the game, that says which player this one is.
     */
    public void receive(EventClient event) {
        answered = true;
        state.setMe(event.getPlayerId());
        event.acceptGeneric(this);
    }

    public void startMove() {
        asked = state.getRequest();
        if (asked != Request.NONE) state.answered();
        answered = false;
    }

    public void endMove() {
        if (asked != Request.NONE && state.getRequest() == Request.NONE && isStillToChoose()) state.ask(asked);
        if (!answered) refuse(NOT_NOW);
    }

    private boolean isStillToChoose() {
        return !state.isOnBreak() && (state.isMyTurn() || !state.isStarted() && state.me().window() == null);
    }

    public void refuse(String reason) {
        state.rejected(reason, false);
    }
}
