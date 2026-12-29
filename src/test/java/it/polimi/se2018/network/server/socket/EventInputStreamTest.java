package it.polimi.se2018.network.server.socket;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;

import static org.junit.jupiter.api.Assertions.*;

class EventInputStreamTest {

    @Test
    void theLimitIsForEachEvent() throws IOException {
        EventInputStream input = new EventInputStream(new ByteArrayInputStream(new byte[30]), 10);
        assertEquals(10, input.read(new byte[10]));
        input.startEvent();
        assertEquals(9, input.read(new byte[9]));
        assertEquals(0, input.read());
        assertThrows(IOException.class, input::read);
    }
}
