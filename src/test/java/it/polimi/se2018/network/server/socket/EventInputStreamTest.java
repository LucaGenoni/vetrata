package it.polimi.se2018.network.server.socket;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.ObjectStreamConstants;

import static org.junit.jupiter.api.Assertions.*;

class EventInputStreamTest {

    private static EventInputStream stream(byte second) {
        byte[] bytes = new byte[30];
        bytes[10] = second;
        return new EventInputStream(new ByteArrayInputStream(bytes), 10);
    }

    /**
     * The reader keeps every event until the next reset, so without it one connection could fill the memory.
     */
    @Test
    void anEventWithoutTheResetIsRefused() throws IOException {
        EventInputStream input = stream((byte) 0);
        input.startEvent();
        assertEquals(10, input.read(new byte[10]));
        input.startEvent();
        assertThrows(IOException.class, input::read);
    }

    @Test
    void theLimitIsForEachEvent() throws IOException {
        EventInputStream input = stream(ObjectStreamConstants.TC_RESET);
        input.startEvent();
        assertEquals(10, input.read(new byte[10]));
        input.startEvent();
        assertEquals(9, input.read(new byte[9]));
        assertEquals(0, input.read());
        assertThrows(IOException.class, input::read);
    }
}
