package it.polimi.se2018.network.server.web;

import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

/**
 * Writes to the server byte by byte, so it can also break the rules.
 */
class RawBrowser implements AutoCloseable {
    static final int TEXT = 0x81;
    static final int FIRST_FRAGMENT = 0x01;
    static final int MIDDLE_FRAGMENT = 0x00;
    static final int LAST_FRAGMENT = 0x80;
    static final int PING = 0x89;
    static final int PONG = 0x8A;
    static final int CLOSE = 0x88;

    record Frame(int first, byte[] content) {
        String text() {
            return new String(content, StandardCharsets.UTF_8);
        }

        int closeCode() {
            return (content[0] & 0xFF) << 8 | content[1] & 0xFF;
        }
    }

    private final Socket socket;
    private final DataInputStream input;

    RawBrowser(int port) throws IOException {
        socket = new Socket("127.0.0.1", port);
        socket.setSoTimeout(5000);
        input = new DataInputStream(socket.getInputStream());
    }

    void write(String text) throws IOException {
        write(text.getBytes(StandardCharsets.UTF_8));
    }

    void write(byte[] bytes) throws IOException {
        socket.getOutputStream().write(bytes);
        socket.getOutputStream().flush();
    }

    static String upgrade(String host, String origin) {
        return "GET /play HTTP/1.1\r\nHost: " + host + "\r\n" + (origin == null ? "" : "Origin: " + origin + "\r\n")
                + "Upgrade: websocket\r\nConnection: keep-alive, Upgrade\r\nSec-WebSocket-Version: 13\r\n"
                + "Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\n\r\n";
    }

    /**
     * @return the status line and the headers.
     */
    String readHead() throws IOException {
        StringBuilder head = new StringBuilder();
        while (!head.toString().endsWith("\r\n\r\n")) head.append((char) input.readUnsignedByte());
        return head.toString();
    }

    String readAll() throws IOException {
        return new String(input.readAllBytes(), StandardCharsets.UTF_8);
    }

    /**
     * Sends a frame with a mask, as the browsers do.
     */
    void send(int first, byte[] content) throws IOException {
        ByteArrayOutputStream frame = new ByteArrayOutputStream();
        frame.write(first);
        if (content.length < 126) {
            frame.write(0x80 | content.length);
        } else {
            frame.write(0x80 | 126);
            frame.write(content.length >> 8);
            frame.write(content.length);
        }
        byte[] mask = {1, 2, 3, (byte) 200};
        frame.writeBytes(mask);
        for (int i = 0; i < content.length; i++) frame.write(content[i] ^ mask[i % 4]);
        write(frame.toByteArray());
    }

    void send(int first, String text) throws IOException {
        send(first, text.getBytes(StandardCharsets.UTF_8));
    }

    Frame read() throws IOException {
        int first = input.readUnsignedByte();
        int length = input.readUnsignedByte();
        if (length == 126) length = input.readUnsignedShort();
        return new Frame(first, input.readNBytes(length));
    }

    @Override
    public void close() throws IOException {
        socket.close();
    }
}
