package it.polimi.se2018.network.server.web;

import java.io.IOException;
import java.net.Socket;
import java.time.Duration;

/**
 * Closes a connection if what is being done with it does not end in time, even when it is blocked while writing.
 */
final class Deadline implements AutoCloseable {
    private final Thread waiting;

    Deadline(Socket socket, Duration time) {
        waiting = Thread.ofVirtual().name("Deadline").start(() -> {
            try {
                Thread.sleep(time);
                socket.close();
            } catch (InterruptedException | IOException _) {
                // done in time, or already closed
            }
        });
    }

    @Override
    public void close() {
        waiting.interrupt();
    }
}
