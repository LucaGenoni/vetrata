package it.polimi.se2018.network;

import org.junit.jupiter.api.Test;

import java.rmi.Remote;
import java.rmi.server.UnicastRemoteObject;

import static org.junit.jupiter.api.Assertions.assertTrue;

class TestRemoteExport {

    /**
     * A client can leave a server of this computer and go to one of the local network.
     */
    @Test
    void theAddressCanChangeDuringTheProgram() throws Exception {
        for (String host : new String[]{"127.0.0.1", "192.0.2.7", "127.0.0.1"}) {
            Remote object = new Remote() {
            };
            Remote reference = RemoteExport.export(object, host, 0, EventFilter.FROM_SERVER);
            UnicastRemoteObject.unexportObject(object, true);
            assertTrue(reference.toString().contains("[" + host + ":"), reference::toString);
        }
    }
}
