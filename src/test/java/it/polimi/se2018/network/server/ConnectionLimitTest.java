package it.polimi.se2018.network.server;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.*;

class ConnectionLimitTest {

    @Test
    void nobodyTakesAllTheConnections() throws Exception {
        ConnectionLimit limit = new ConnectionLimit(3, 2);
        InetAddress first = InetAddress.getByName("10.0.0.1");
        InetAddress second = InetAddress.getByName("10.0.0.2");
        assertTrue(limit.enter(first) && limit.enter(first));
        assertFalse(limit.enter(first));
        assertTrue(limit.enter(second));
        assertFalse(limit.enter(second));
        limit.leave(first);
        assertTrue(limit.enter(second));
    }
}
