package it.polimi.se2018.network.server.socket;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Limits the bytes of each event. The filter of the classes can't do it, because it doesn't see the length of a text.
 */
class EventInputStream extends FilterInputStream {
    private final int maxBytes;
    private int left;

    EventInputStream(InputStream input, int maxBytes) {
        super(input);
        this.maxBytes = maxBytes;
        left = maxBytes;
    }

    /**
     * To be called before reading each event.
     */
    void startEvent() {
        left = maxBytes;
    }

    @Override
    public int read() throws IOException {
        int read = super.read();
        if (read >= 0) consume(1);
        return read;
    }

    @Override
    public int read(byte[] buffer, int offset, int length) throws IOException {
        int read = super.read(buffer, offset, length);
        if (read > 0) consume(read);
        return read;
    }

    private void consume(int bytes) throws IOException {
        left -= bytes;
        if (left < 0) throw new IOException("Event too long");
    }
}
