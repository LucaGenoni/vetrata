package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

/**
 * The last move was accepted.
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class MessageOk extends EventClientFromController {
    private final String messageConfirm;
    private final boolean showTurnMenu;

    /**
     * @param messageConfirm text for the player.
     * @param showTurnMenu true if the player has to choose another move.
     */
    public MessageOk(String messageConfirm, boolean showTurnMenu) {
        this.messageConfirm = messageConfirm;
        this.showTurnMenu = showTurnMenu;
    }

    public String getMessageConfirm() {
        return messageConfirm;
    }

    public boolean isShowTurnMenu() {
        return showTurnMenu;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
