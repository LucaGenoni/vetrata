package it.polimi.se2018.network.client.rmi;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;

/**
 * The object of the client that the server calls.
 *
 * @author DavideMammarella
 */
class RemoteClientReceiver implements RMIClientInterface {
    private final RMIClient client;

    RemoteClientReceiver(RMIClient client) {
        this.client = client;
    }

    @Override
    public void notifyTheClient(EventClient message) {
        client.sendEventToUIInterface(message);
    }

    @Override
    public void ping() {
        // answering is enough
    }
}
