package it.polimi.se2018.list_event.event_received_by_view;

/**
 * Tells the client that the server is still connected, there is nothing to show.
 */
public class ClientKeepAlive extends EventClient {

    @Override
    public void acceptGeneric(ViewVisitor visitor) {
    }
}
