package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;

/**
 * What the game needs from the outside: someone that delivers its events to the players.
 */
public interface GameListener {

    /**
     * @param event event for the player {@link EventClient#getPlayerId()}.
     */
    void sendEventToView(EventClient event);

    /**
     * The game is over, no other event will follow.
     */
    void gameEnded();
}
