package it.polimi.se2018.network.discovery;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.DatagramPacket;
import java.net.InetAddress;
import java.util.Arrays;
import java.util.Optional;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestDiscoveryPacket {
    private static final InetAddress SENDER = InetAddress.getLoopbackAddress();
    private static final int VERSION = 8;
    private static final int PORTS = 9;
    private static final int NAME_LENGTH = 14;
    private static final int NAME = 15;

    private static DatagramPacket packet(byte[] content) {
        return new DatagramPacket(content, content.length);
    }

    private static Optional<FoundServer> read(byte[] content) {
        return DiscoveryPacket.readAnswer(packet(content), SENDER);
    }

    private static byte[] answer() {
        return DiscoveryPacket.answer("PC-Luca", 16180, 65535, 2);
    }

    private static byte[] answerWith(int position, int value) {
        byte[] changed = answer();
        changed[position] = (byte) value;
        return changed;
    }

    @Test
    void theAnswerIsReadAsItWasWritten() {
        assertEquals(Optional.of(new FoundServer(SENDER, "PC-Luca", 16180, 65535, 2)), read(answer()));
    }

    @Test
    void theAnswerIsNotLongerThanTheQuestion() {
        assertTrue(DiscoveryPacket.isQuestion(packet(DiscoveryPacket.question())));
        assertEquals(DiscoveryPacket.question().length, answer().length);
    }

    @ParameterizedTest
    @CsvSource({"PC\u001b[2J,PC--2J", "'',Server", "perché no,perché no"})
    void theNameIsCleaned(String name, String expected) {
        assertEquals(expected, read(DiscoveryPacket.answer(name, 1, 1, 0)).orElseThrow().name());
    }

    @Test
    void aLongNameIsCutAndTheCountOfThePlayersToo() {
        // letters of four bytes
        FoundServer server = read(DiscoveryPacket.answer("\uD840\uDC00".repeat(40), 1, 1, 1000)).orElseThrow();
        assertEquals("\uD840\uDC00".repeat(32), server.name());
        assertEquals(255, server.waitingPlayers());
    }

    @ParameterizedTest
    @ValueSource(ints = {0, 1, 8, 9, 15, DiscoveryPacket.SIZE - 1, DiscoveryPacket.SIZE + 1, 60_000})
    void refusesTheOtherSizes(int size) {
        assertEquals(Optional.empty(), read(Arrays.copyOf(answer(), size)));
        assertFalse(DiscoveryPacket.isQuestion(packet(Arrays.copyOf(DiscoveryPacket.question(), size))));
    }

    @Test
    void refusesTheWrongContents() {
        assertEquals(Optional.empty(), read(DiscoveryPacket.question()));
        assertFalse(DiscoveryPacket.isQuestion(packet(answer())));
        assertEquals(Optional.empty(), read(answerWith(0, 'X')));
        assertEquals(Optional.empty(), read(answerWith(VERSION, 2)));
        assertEquals(Optional.empty(), read(answerWith(NAME_LENGTH, 0)));
        assertEquals(Optional.empty(), read(answerWith(NAME_LENGTH, 33)));
        assertEquals(Optional.empty(), read(answerWith(NAME_LENGTH, 255)));
        assertEquals(Optional.empty(), read(answerWith(NAME, '\n')));
        assertEquals(Optional.empty(), read(answerWith(NAME, 0xFF)));
        byte[] withoutPorts = answer();
        Arrays.fill(withoutPorts, PORTS, PORTS + 4, (byte) 0);
        assertEquals(Optional.empty(), read(withoutPorts));
    }

    @Test
    void randomBytesNeverFail() {
        Random random = new Random(1);
        for (int i = 0; i < 20_000; i++) {
            byte[] content = answer();
            byte[] noise = new byte[content.length - PORTS];
            random.nextBytes(noise);
            System.arraycopy(noise, 0, content, PORTS, noise.length);
            read(content).ifPresent(server -> assertTrue(server.name().length() <= 2 * DiscoveryPacket.MAX_NAME_LENGTH));
        }
    }
}
