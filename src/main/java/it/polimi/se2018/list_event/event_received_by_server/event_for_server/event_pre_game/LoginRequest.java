package it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game;

import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGame;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.EventPreGameVisitor;

public class LoginRequest extends EventPreGame {
    private final String nickname;

    public LoginRequest(String nickname) {
        this.nickname = nickname;
    }

    public String getNickname() {
        return nickname;
    }

    @Override
    public void acceptPreGame(EventPreGameVisitor visitor) {
        visitor.visit(this);
    }
}
