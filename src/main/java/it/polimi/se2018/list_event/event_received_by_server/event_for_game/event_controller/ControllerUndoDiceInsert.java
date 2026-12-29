package it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;

/**
 * The player interrupts the move in progress
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class ControllerUndoDiceInsert extends EventController {
    @Override
    public void acceptInGame(ControllerVisitor visitor) {
        visitor.visit(this);
    }
}
