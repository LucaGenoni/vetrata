package it.polimi.se2018.network.server.socket;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.ObjectStreamConstants;

/**
 * Limits the bytes of each event, and asks for a reset between two of them: without it the reader keeps all the events
 * of the connection in memory. The filter of the classes can't do it, because it doesn't see the length of a text.
 */
class EventInputStream extends FilterInputStream {
    private final int maxBytes;
    private int left;
    private boolean started;
    private boolean resetAwaited;

    EventInputStream(InputStream input, int maxBytes) {
        super(input);
        this.maxBytes = maxBytes;
        left = maxBytes;
    }

    /**
     * To be called before reading each event.
     */
    void startEvent() {
        resetAwaited = started;
        started = true;
        left = maxBytes;
    }

    @Override
    public int read() throws IOException {
        int read = super.read();
        if (read >= 0) consume(1, read);
        return read;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        int read = super.read(buffer, offset, length);
        if (read > 0) consume(read, buffer[offset]);
        return read;
    }

    private void consume(int bytes, int first) throws IOException {
        if (resetAwaited && first != ObjectStreamConstants.TC_RESET) throw new IOException("Event without a reset before");
        resetAwaited = false;
        left -= bytes;
        if (left < 0) throw new IOException("Event too long");
    }
}
