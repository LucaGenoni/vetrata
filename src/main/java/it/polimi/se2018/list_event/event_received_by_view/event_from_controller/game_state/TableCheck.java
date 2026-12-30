package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * At the beginning of each round, and at the end, says how the table is for the model: who has followed all the
 * changes must have the same one.
 */
public class TableCheck extends EventClientFromController {
    private final int round;
    private final String sum;

    /**
     * @param round from 0 for the first one, the number of rounds at the end of the game.
     * @param sum   see {@link it.polimi.se2018.model.TableText#sum}.
     */
    public TableCheck(int round, String sum) {
        this.round = round;
        this.sum = sum;
    }

    public int getRound() {
        return round;
    }

    public String getSum() {
        return sum;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
