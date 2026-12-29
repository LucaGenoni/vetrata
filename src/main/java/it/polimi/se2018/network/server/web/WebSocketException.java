package it.polimi.se2018.network.server.web;

import java.io.IOException;

/**
 * The other side broke the rules of the protocol.
 */
class WebSocketException extends IOException {
    private final int closeCode;

    WebSocketException(int closeCode, String message) {
        super(message);
        this.closeCode = closeCode;
    }

    int getCloseCode() {
        return closeCode;
    }
}
