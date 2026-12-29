package it.polimi.se2018.network.discovery;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.BindException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * True packets, that never leave this computer.
 */
class TestDiscovery {
    private static final InetAddress HERE = InetAddress.getLoopbackAddress();

    private final List<DiscoveryResponder> servers = new ArrayList<>();
    private int firstPort;
    private ServerFinder finder;

    @BeforeEach
    void choosePorts() throws IOException {
        try (DatagramSocket free = new DatagramSocket(0)) {
            firstPort = Math.min(free.getLocalPort(), 65535 - DiscoveryPacket.PORTS);
        }
        finder = new ServerFinder(firstPort, () -> List.of(HERE));
    }

    @AfterEach
    void close() {
        servers.forEach(DiscoveryResponder::close);
    }

    private void open(String name, int socketPort, int rmiPort) throws IOException {
        servers.add(new DiscoveryResponder(firstPort, name, socketPort, rmiPort, () -> 1));
    }

    @Test
    void withoutServersTheListIsEmpty() {
        assertEquals(List.of(), finder.find());
    }

    @Test
    void theServersOfTheSameComputerAreAllFoundOnce() throws IOException {
        open("Beta", 0, 3000);
        open("Alfa", 1000, 2000);
        assertEquals(List.of(new FoundServer(HERE, "Alfa", 1000, 2000, 1), new FoundServer(HERE, "Beta", 0, 3000, 1)),
                finder.find());
    }

    @Test
    void theSocketIsPreferred() {
        FoundServer both = new FoundServer(HERE, "Alfa", 1000, 2000, 0);
        assertEquals("1 1000", both.protocol() + " " + both.port());
        FoundServer onlyRmi = new FoundServer(HERE, "Beta", 0, 3000, 0);
        assertEquals("0 3000", onlyRmi.protocol() + " " + onlyRmi.port());
    }

    @Test
    void aClosedServerDisappearsAndFreesItsPort() throws IOException {
        for (int i = 0; i <= DiscoveryPacket.PORTS; i++) {
            open("Alfa", 1000, 2000);
            servers.removeLast().close();
        }
        assertEquals(List.of(), finder.find());
    }

    @Test
    void tooManyServersGetAnError() throws IOException {
        for (int i = 1; i <= DiscoveryPacket.PORTS; i++) open("Alfa", i, 0);
        assertThrows(BindException.class, () -> open("Alfa", 9, 0));
        assertEquals(DiscoveryPacket.PORTS, finder.find().size());
    }

    @Test
    void theServerIgnoresTheWrongPacketsAndGoesOn() throws IOException {
        AtomicInteger answers = new AtomicInteger();
        servers.add(new DiscoveryResponder(firstPort, "Alfa", 1, 0, answers::incrementAndGet));
        try (DatagramSocket socket = new DatagramSocket()) {
            for (int size : new int[]{0, 1, DiscoveryPacket.SIZE, DiscoveryPacket.SIZE + 1, 5000})
                socket.send(new DatagramPacket(new byte[size], size, HERE, firstPort));
        }
        assertEquals(1, finder.find().size());
        assertTrue(answers.get() <= 2, "Only the two questions of the search have an answer");
    }

    @Test
    void theClientIgnoresTheWrongAnswers() throws IOException {
        try (DatagramSocket liar = new DatagramSocket(firstPort)) {
            Thread.ofVirtual().start(() -> answerBadly(liar));
            open("Alfa", 1000, 2000);
            assertEquals(List.of("Alfa"), finder.find().stream().map(FoundServer::name).toList());
        }
    }

    private static void answerBadly(DatagramSocket liar) {
        try {
            while (true) {
                DatagramPacket question = DiscoveryPacket.empty();
                liar.receive(question);
                for (int size : new int[]{0, 10, DiscoveryPacket.SIZE, 9000})
                    liar.send(new DatagramPacket(new byte[size], size, question.getSocketAddress()));
            }
        } catch (IOException _) {
            // the test is over
        }
    }
}
