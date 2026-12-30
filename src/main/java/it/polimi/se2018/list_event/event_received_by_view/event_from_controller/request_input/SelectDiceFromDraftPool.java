package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;
import it.polimi.se2018.model.dice.DiceStack;

/**
 * Asks the view to select a Dice from dicePool
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class SelectDiceFromDraftPool extends EventClientFromController {
    private final DiceStack allowed;

    public SelectDiceFromDraftPool() {
        this(null);
    }

    /**
     * @param allowed the only dice that can be chosen, null for any.
     */
    public SelectDiceFromDraftPool(DiceStack allowed) {
        this.allowed = allowed;
    }

    public DiceStack getAllowed() {
        return allowed;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
