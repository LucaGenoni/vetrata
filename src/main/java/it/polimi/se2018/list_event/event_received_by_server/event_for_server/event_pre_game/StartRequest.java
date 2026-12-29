package it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game;

import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGame;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGameVisitor;

/**
 * Everyone is there: the first player of the room doesn't want to wait for the end of the countdown.
 */
public class StartRequest extends EventPreGame {
    @Override
    public void acceptPreGame(EventPreGameVisitor visitor) {
        visitor.visit(this);
    }
}
