package it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;

/**
 * The player is satisfied with what the card has done, the rest was optional.
 */
public class ControllerEnough extends EventController {
    @Override
    public void acceptInGame(ControllerVisitor visitor) {
        visitor.visit(this);
    }
}
