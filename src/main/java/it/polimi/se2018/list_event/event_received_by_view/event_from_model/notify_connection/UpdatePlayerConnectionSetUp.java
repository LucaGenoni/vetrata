package it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;

/**
 * A player joined or left the room before the start of the game
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class UpdatePlayerConnectionSetUp extends EventClientFromModel {
    private final String nickname;
    private final boolean connected;

    public UpdatePlayerConnectionSetUp(String nickname, boolean connected) {
        this.nickname = nickname;
        this.connected = connected;
    }

    public String getNickname() {
        return nickname;
    }

    public boolean isConnected() {
        return connected;
    }

    @Override
    public void acceptModelEvent(ViewModelVisitor visitor) {
        visitor.visit(this);
    }
}
