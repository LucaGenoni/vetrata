package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * Asks for a number, that together with the ones of the others decides cards and dice.
 */
public class LuckRequest extends EventClientFromController {
    private final String commit;

    /**
     * @param commit fingerprint of the number of the server, that from now on can't change.
     */
    public LuckRequest(String commit) {
        this.commit = commit;
    }

    public String getCommit() {
        return commit;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
