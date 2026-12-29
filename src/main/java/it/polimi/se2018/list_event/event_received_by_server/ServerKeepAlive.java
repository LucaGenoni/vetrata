package it.polimi.se2018.list_event.event_received_by_server;

/**
 * Tells the server that the client is still connected, there is nothing to do.
 */
public class ServerKeepAlive extends EventServer {

    @Override
    public void acceptGeneric(ServerVisitor visitor) {
    }
}
