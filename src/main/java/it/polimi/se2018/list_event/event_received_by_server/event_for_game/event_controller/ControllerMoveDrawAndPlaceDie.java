package it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;

/**
 * The controller receives the command for the normal move
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class ControllerMoveDrawAndPlaceDie extends EventController {
    private static final int NOT_CHOSEN = -1;

    private final int die;

    /**
     * The player will be asked for the die.
     */
    public ControllerMoveDrawAndPlaceDie() {
        this(NOT_CHOSEN);
    }

    /**
     * @param die position in the draft pool of the die to place. If another one was in hand it goes back.
     */
    public ControllerMoveDrawAndPlaceDie(int die) {
        this.die = die;
    }

    public boolean isDieChosen() {
        return die != NOT_CHOSEN;
    }

    public int getDie() {
        return die;
    }

    @Override
    public void acceptInGame(ControllerVisitor visitor) {
        visitor.visit(this);
    }
}
