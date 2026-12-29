package it.polimi.se2018.network.discovery;

import java.net.DatagramPacket;
import java.net.InetAddress;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The two packets of the search. The question is a mark and the version; the answer adds the ports, two bytes each, the
 * players in one byte and the name after its length. Both are filled with zeros up to the same size, so nobody can use
 * a server to send to someone else more than he receives.
 */
final class DiscoveryPacket {
    static final int SIZE = 144;
    static final int MAX_NAME_LENGTH = 32;
    /** How many ports the servers of the same computer can share out. */
    static final int PORTS = 4;

    private static final byte[] QUESTION = "VETRATA?".getBytes(StandardCharsets.US_ASCII);
    private static final byte[] ANSWER = "VETRATA!".getBytes(StandardCharsets.US_ASCII);
    private static final byte VERSION = 1;
    // a control character could change the terminal of the player
    private static final Pattern NAME = Pattern.compile("[\\p{L}\\p{N} ._-]{1," + MAX_NAME_LENGTH + "}");

    private DiscoveryPacket() {
    }

    /**
     * @return a packet to fill, larger than the valid ones so that the longer ones are recognized.
     */
    static DatagramPacket empty() {
        return new DatagramPacket(new byte[SIZE + 1], SIZE + 1);
    }

    static byte[] question() {
        return start(QUESTION).array();
    }

    static boolean isQuestion(DatagramPacket packet) {
        return open(packet, QUESTION).isPresent();
    }

    static byte[] answer(String name, int socketPort, int rmiPort, int waitingPlayers) {
        byte[] text = clean(name).getBytes(StandardCharsets.UTF_8);
        return start(ANSWER).putShort((short) socketPort).putShort((short) rmiPort)
                .put((byte) Math.min(waitingPlayers, 255)).put((byte) text.length).put(text).array();
    }

    private static String clean(String name) {
        String allowed = name.replaceAll("[^\\p{L}\\p{N} ._-]", "-");
        int[] shortened = allowed.codePoints().limit(MAX_NAME_LENGTH).toArray();
        return shortened.length == 0 ? "Server" : new String(shortened, 0, shortened.length);
    }

    /**
     * @param from address of the server, never taken from the content.
     * @return nothing if the packet is not a valid answer.
     */
    static Optional<FoundServer> readAnswer(DatagramPacket packet, InetAddress from) {
        return open(packet, ANSWER).flatMap(content -> readServer(content, from));
    }

    private static Optional<FoundServer> readServer(ByteBuffer content, InetAddress from) {
        int socketPort = Short.toUnsignedInt(content.getShort());
        int rmiPort = Short.toUnsignedInt(content.getShort());
        int waitingPlayers = Byte.toUnsignedInt(content.get());
        int length = Byte.toUnsignedInt(content.get());
        if (length > content.remaining() || socketPort + rmiPort == 0) return Optional.empty();
        byte[] text = new byte[length];
        content.get(text);
        String name = new String(text, StandardCharsets.UTF_8);
        if (!NAME.matcher(name).matches()) return Optional.empty();
        return Optional.of(new FoundServer(from, name, socketPort, rmiPort, waitingPlayers));
    }

    private static ByteBuffer start(byte[] mark) {
        return ByteBuffer.allocate(SIZE).put(mark).put(VERSION);
    }

    /**
     * @return what follows the mark and the version, nothing if they or the size are wrong.
     */
    private static Optional<ByteBuffer> open(DatagramPacket packet, byte[] mark) {
        if (packet.getLength() != SIZE) return Optional.empty();
        ByteBuffer content = ByteBuffer.wrap(packet.getData(), packet.getOffset(), SIZE);
        byte[] found = new byte[mark.length];
        content.get(found);
        return Arrays.equals(found, mark) && content.get() == VERSION ? Optional.of(content) : Optional.empty();
    }
}
