package it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game;

import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGame;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGameVisitor;

/**
 * The number of a player, see {@link it.polimi.se2018.fair.Luck}.
 */
public class LuckAnswer extends EventPreGame {
    private final String number;

    public LuckAnswer(String number) {
        this.number = number;
    }

    public String getNumber() {
        return number;
    }

    @Override
    public void acceptPreGame(EventPreGameVisitor visitor) {
        visitor.visit(this);
    }
}
