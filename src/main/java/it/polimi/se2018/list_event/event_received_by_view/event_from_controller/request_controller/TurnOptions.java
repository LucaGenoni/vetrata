package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;
import it.polimi.se2018.model.dice.DiceStack;

/**
 * What the player can do in the turn. It comes before each request, so the view can show it together with the request.
 */
public class TurnOptions extends EventClientFromController {

    /**
     * What the player gets going back by one step.
     */
    public enum Back {
        /**
         * There is no way back: nothing was done, or a new die has been seen.
         */
        NONE,
        DIE_TO_POOL,
        CARD,
        DIE_TO_HAND,
        /**
         * The last question again.
         */
        QUESTION
    }

    public static final int NO_CARD = -1;

    private final DiceStack dice;
    private final String[] cardProblems;
    private final int cardInUse;
    private final Back back;
    private final boolean enough;

    /**
     * @param dice         dice of the draft pool that can be placed.
     * @param cardProblems for each tool card why it can't be used, empty if it can.
     * @param cardInUse    position of the card in use, or {@link #NO_CARD}.
     * @param enough       true if the rest of the card in use is optional.
     */
    public TurnOptions(DiceStack dice, String[] cardProblems, int cardInUse, Back back, boolean enough) {
        this.dice = dice;
        this.cardProblems = cardProblems;
        this.cardInUse = cardInUse;
        this.back = back;
        this.enough = enough;
    }

    public TurnOptions during(int card, Back newBack, boolean isEnough) {
        return new TurnOptions(dice, cardProblems, card, newBack, isEnough);
    }

    public DiceStack getDice() {
        return dice;
    }

    public String[] getCardProblems() {
        return cardProblems;
    }

    public int getCardInUse() {
        return cardInUse;
    }

    public Back getBack() {
        return back;
    }

    public boolean isEnough() {
        return enough;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
