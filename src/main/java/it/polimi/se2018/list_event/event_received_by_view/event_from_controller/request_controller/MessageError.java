package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * The last move was refused.
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class MessageError extends EventClientFromController {
    private final String message;
    private final boolean showMenuTurn;

    /**
     * @param message text for the player.
     * @param showMenuTurn true if the player has to choose another move.
     */
    public MessageError(String message, boolean showMenuTurn) {
        this.message = message;
        this.showMenuTurn = showMenuTurn;
    }

    public String getMessage() {
        return message;
    }

    public boolean isShowMenuTurn() {
        return showMenuTurn;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
