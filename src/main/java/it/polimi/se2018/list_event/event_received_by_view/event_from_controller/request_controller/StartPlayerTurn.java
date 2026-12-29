package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * Tells the view to Start the turn.
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class StartPlayerTurn extends EventClientFromController {
    private final int turn;

    /**
     * @param turn number of the turn from the start of the game, the moves of the player must carry it.
     */
    public StartPlayerTurn(int turn) {
        this.turn = turn;
    }

    public int getTurn() {
        return turn;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
