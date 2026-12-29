package it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;

import java.time.Duration;

/**
 * Tells the view how much time is left: to start the game, for the turn or for the return of a player.
 */
public class Countdown extends EventClientFromController {
    private final int seconds;

    /**
     * @param timeLeft zero if there is nothing to wait for.
     */
    public Countdown(Duration timeLeft) {
        seconds = (int) Math.ceilDiv(timeLeft.toMillis(), 1000);
    }

    public int getSeconds() {
        return seconds;
    }

    @Override
    public void acceptControllerEvent(ViewControllerVisitor visitor) {
        visitor.visit(this);
    }
}
