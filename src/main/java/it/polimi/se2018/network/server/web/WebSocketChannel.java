package it.polimi.se2018.network.server.web;

import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.Socket;
import java.nio.ByteBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.Arrays;
import java.util.Base64;
import java.util.concurrent.locks.ReentrantLock;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Text messages on a WebSocket already open, from the side of the server (RFC 6455).
 * One thread reads; any thread can write.
 */
class WebSocketChannel {
    static final int NORMAL = 1000;
    static final int PROTOCOL_ERROR = 1002;
    static final int NOT_TEXT = 1003;
    static final int WRONG_TEXT = 1007;
    static final int TOO_BIG = 1009;

    private static final Logger LOGGER = Logger.getLogger(WebSocketChannel.class.getName());
    private static final String KEY_SUFFIX = "258EAFA5-E914-47DA-95CA-C5AB0DC85B11";
    private static final Duration GOODBYE = Duration.ofSeconds(1);
    private static final int MAX_CONTROL_BYTES = 125;

    private static final int CONTINUATION = 0;
    private static final int TEXT = 1;
    private static final int BINARY = 2;
    private static final int CLOSE = 8;
    private static final int PING = 9;
    private static final int PONG = 10;

    private final Socket socket;
    private final DataInputStream input;
    private final OutputStream output;
    private final int maxBytes;
    private final ReentrantLock writing = new ReentrantLock();
    private boolean closeSent; // only with the lock

    private record Frame(boolean last, int type, byte[] content) {
    }

    /**
     * @param maxBytes longest message accepted.
     */
    WebSocketChannel(Socket socket, InputStream input, int maxBytes) throws IOException {
        this.socket = socket;
        this.input = new DataInputStream(input);
        this.maxBytes = maxBytes;
        output = socket.getOutputStream();
    }

    /**
     * @return what the server answers to the key of the client.
     */
    static String accept(String key) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-1").digest((key + KEY_SUFFIX).getBytes(StandardCharsets.US_ASCII));
            return Base64.getEncoder().encodeToString(hash);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    //------------------------------------------------------------------------------------------------------------------
    // READING
    //------------------------------------------------------------------------------------------------------------------

    /**
     * Waits for a message. The pings are answered in the meantime.
     *
     * @return null if the other side closed the connection.
     * @throws WebSocketException if the other side broke the rules.
     */
    String read() throws IOException {
        byte[] message = null;
        while (true) {
            Frame frame = readFrame(message == null ? 0 : message.length);
            switch (frame.type()) {
                case CLOSE -> {
                    return null;
                }
                case PING -> write(PONG, frame.content());
                case PONG -> {
                    // nobody asked, but it is allowed
                }
                case BINARY -> throw new WebSocketException(NOT_TEXT, "Binary message");
                case TEXT, CONTINUATION -> {
                    if ((frame.type() == TEXT) != (message == null))
                        throw new WebSocketException(PROTOCOL_ERROR, "Fragments out of order");
                    message = message == null ? frame.content() : join(message, frame.content());
                    if (frame.last()) return decode(message);
                }
                default -> throw new WebSocketException(PROTOCOL_ERROR, "Unknown frame");
            }
        }
    }

    /**
     * @param alreadyRead bytes of the fragments that came before.
     */
    private Frame readFrame(int alreadyRead) throws IOException {
        int first = input.readUnsignedByte();
        int second = input.readUnsignedByte();
        boolean last = (first & 0x80) != 0;
        int type = first & 0x0F;
        if ((first & 0x70) != 0) throw new WebSocketException(PROTOCOL_ERROR, "Unknown extension");
        if ((second & 0x80) == 0) throw new WebSocketException(PROTOCOL_ERROR, "Frame without a mask");
        long length = second & 0x7F;
        boolean control = type >= CLOSE;
        if (control && (!last || length > MAX_CONTROL_BYTES))
            throw new WebSocketException(PROTOCOL_ERROR, "Wrong control frame");
        if (length == 126) length = input.readUnsignedShort();
        else if (length == 127) length = input.readLong();
        if (!control && (length < 0 || length > maxBytes - alreadyRead))
            throw new WebSocketException(TOO_BIG, "Message too long");
        byte[] mask = readExactly(4);
        byte[] content = readExactly((int) length);
        for (int i = 0; i < content.length; i++) content[i] ^= mask[i % 4];
        return new Frame(last, type, content);
    }

    private byte[] readExactly(int length) throws IOException {
        byte[] bytes = input.readNBytes(length);
        if (bytes.length < length) throw new EOFException();
        return bytes;
    }

    private static byte[] join(byte[] first, byte[] second) {
        byte[] joined = Arrays.copyOf(first, first.length + second.length);
        System.arraycopy(second, 0, joined, first.length, second.length);
        return joined;
    }

    private static String decode(byte[] text) throws WebSocketException {
        try {
            return StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(text)).toString();
        } catch (CharacterCodingException _) {
            throw new WebSocketException(WRONG_TEXT, "Not UTF-8");
        }
    }

    //------------------------------------------------------------------------------------------------------------------
    // WRITING
    //------------------------------------------------------------------------------------------------------------------

    void send(String text) throws IOException {
        write(TEXT, text.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * After the goodbye nothing else leaves.
     */
    private void write(int type, byte[] content) throws IOException {
        ByteBuffer frame = ByteBuffer.allocate(content.length + 10);
        frame.put((byte) (0x80 | type));
        if (content.length <= MAX_CONTROL_BYTES) frame.put((byte) content.length);
        else if (content.length <= 0xFFFF) frame.put((byte) 126).putShort((short) content.length);
        else frame.put((byte) 127).putLong(content.length);
        frame.put(content);
        writing.lock();
        try {
            if (closeSent) return;
            closeSent = type == CLOSE;
            output.write(frame.array(), 0, frame.position());
            output.flush();
        } finally {
            writing.unlock();
        }
    }

    /**
     * Says goodbye without waiting. The connection ends when the other side answers, or after a moment.
     *
     * @param lastMessage sent before the goodbye, null if there is none.
     */
    void close(String lastMessage) {
        // never stopped, so it also frees who is blocked while writing
        new Deadline(socket, GOODBYE);
        Thread.ofVirtual().name("WebSocket goodbye").start(() -> {
            try {
                if (lastMessage != null) send(lastMessage);
                writeClose(NORMAL);
            } catch (IOException ex) {
                LOGGER.log(Level.FINE, "Closed without a goodbye", ex);
            }
        });
    }

    private void writeClose(int code) throws IOException {
        write(CLOSE, new byte[]{(byte) (code >> 8), (byte) code});
    }

    /**
     * Says goodbye and closes, from the thread that reads. For a moment what still arrives is thrown away,
     * otherwise the system could drop the goodbye too.
     */
    void finish(int code) throws IOException {
        try (Deadline _ = new Deadline(socket, GOODBYE)) {
            writeClose(code);
            socket.shutdownOutput();
            input.transferTo(OutputStream.nullOutputStream());
        } finally {
            socket.close();
        }
    }
}
