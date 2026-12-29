package it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;

/**
 * The numbers that answer the last request: a cell, a die or a value
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class ControllerInfoEffect extends EventController {
    private int[] info;

    public int[] getInfo() {
        return info;
    }

    public void setInfo(int[] info) {
        this.info = info;
    }

    @Override
    public void acceptInGame(ControllerVisitor visitor) {
        visitor.visit(this);
    }
}
