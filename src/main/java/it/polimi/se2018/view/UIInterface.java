package it.polimi.se2018.view;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;

/**
 * What the network needs from a user interface.
 */
public interface UIInterface {

    /**
     * Called by the threads of the network, it must not wait for the player.
     */
    void showEventView(EventClient eventClient);
}
