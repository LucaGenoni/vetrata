package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * The game is over: here is all that happened, to play it again and see if it was fair.
 */
public class GameProof extends EventClientFromController {
    private final String json;

    /**
     * @param json see {@link it.polimi.se2018.fair.GameRecorder}.
     */
    public GameProof(String json) {
        this.json = json;
    }

    public String getJson() {
        return json;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
