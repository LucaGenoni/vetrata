package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * Asks the view to active the window of the player
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class SelectCellOfWindow extends EventClientFromController {
    private final boolean[][] cells;

    /**
     * @param cells for each cell, true if it can be chosen.
     */
    public SelectCellOfWindow(boolean[][] cells) {
        this.cells = cells;
    }

    public boolean[][] getCells() {
        return cells;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
