package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;
import it.polimi.se2018.model.dice.DiceStack;

/**
 * What the player can do in the turn. It comes before each request, so the view can show it together with the request.
 */
public class TurnOptions extends EventClientFromController {

    /**
     * What happens if the player stops the move.
     */
    public enum Stop {
        /**
         * There is nothing to stop, or it can't go back.
         */
        NONE,
        /**
         * Everything is as before the move.
         */
        UNDO,
        /**
         * What is already done stays: the rest of the card was optional.
         */
        ENOUGH
    }

    public static final int NO_CARD = -1;

    private final DiceStack dice;
    private final String[] cardProblems;
    private final int cardInUse;
    private final Stop stop;

    /**
     * @param dice         dice of the draft pool that can be placed.
     * @param cardProblems for each tool card why it can't be used, empty if it can.
     * @param cardInUse    position of the card in use, or {@link #NO_CARD}.
     */
    public TurnOptions(DiceStack dice, String[] cardProblems, int cardInUse, Stop stop) {
        this.dice = dice;
        this.cardProblems = cardProblems;
        this.cardInUse = cardInUse;
        this.stop = stop;
    }

    public TurnOptions during(int card, Stop newStop) {
        return new TurnOptions(dice, cardProblems, card, newStop);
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

    public Stop getStop() {
        return stop;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
