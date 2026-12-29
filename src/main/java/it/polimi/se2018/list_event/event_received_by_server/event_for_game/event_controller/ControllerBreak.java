package it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;

/**
 * Any player can stop the time for everyone, and start it again.
 */
public class ControllerBreak extends EventController {
    private final boolean start;

    /**
     * @param start true to begin the break, false to go on with the game.
     */
    public ControllerBreak(boolean start) {
        this.start = start;
    }

    public boolean isStart() {
        return start;
    }

    @Override
    public void acceptInGame(ControllerVisitor visitor) {
        visitor.visit(this);
    }
}
