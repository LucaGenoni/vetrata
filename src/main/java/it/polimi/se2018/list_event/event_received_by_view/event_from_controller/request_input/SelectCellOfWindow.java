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
    private final int[][][] gains;

    /**
     * @param cells for each cell, true if it can be chosen.
     * @param gains how the points change with the die in hand in each cell, as in UpdateCurrentPoint. Empty if there is
     *              no die to place.
     */
    public SelectCellOfWindow(boolean[][] cells, int[][][] gains) {
        this.cells = cells;
        this.gains = gains;
    }

    public int[][][] getGains() {
        return gains;
    }

    public boolean[][] getCells() {
        return cells;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
