package it.polimi.se2018.view;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;

/**
 * What the network needs from a user interface.
 */
public interface UIInterface {

    /**
     * Shown under the final ranking: two players with the same total look equal without it. The order is the one of
     * the ranking in the model.
     */
    String TIE_RULE = "A parità di punti vince chi ne ha di più con l'obiettivo segreto, poi chi ha più segnalini "
            + "rimasti, poi chi ha cominciato più tardi l'ultimo round.";

    /**
     * Called by the threads of the network, it must not wait for the player.
     */
    void showEventView(EventClient eventClient);
}
