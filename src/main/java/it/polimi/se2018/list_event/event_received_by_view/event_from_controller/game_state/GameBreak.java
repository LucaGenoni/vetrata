package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * A player has asked for a break, or the break is over. After it the requests are sent again.
 */
public class GameBreak extends EventClientFromController {
    public static final int NOBODY = -1;

    private final int owner;

    /**
     * @param owner player that asked for the break, or {@link #NOBODY} if it is over.
     */
    public GameBreak(int owner) {
        this.owner = owner;
    }

    public int getOwner() {
        return owner;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
