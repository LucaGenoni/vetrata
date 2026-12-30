package it.polimi.se2018.network.discovery;

import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.network.LocalNetwork;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Asks to all the computers of the local networks if they have a server.
 */
public class ServerFinder implements ServerSearch {
    private static final Logger LOGGER = Logger.getLogger(ServerFinder.class.getName());
    // a packet can be lost, so the question is repeated
    private static final int ATTEMPTS = 2;
    private static final long ATTEMPT_NANOS = TimeUnit.MILLISECONDS.toNanos(500);
    private static final int MAX_SERVERS = 50;
    private static final Comparator<FoundServer> ORDER = Comparator.comparing(FoundServer::name)
            .thenComparing(FoundServer::host).thenComparing(FoundServer::port);

    private final int firstPort;
    private final Supplier<List<InetAddress>> targets;

    public ServerFinder() {
        this(ConnectionSettings.load().discoveryPort(), ServerFinder::everyone);
    }

    ServerFinder(int firstPort, Supplier<List<InetAddress>> targets) {
        this.firstPort = firstPort;
        this.targets = targets;
    }

    /**
     * The loopback address is for a server on this computer when there is no network.
     */
    private static List<InetAddress> everyone() {
        return Stream.concat(Stream.of(InetAddress.getLoopbackAddress()),
                LocalNetwork.broadcastAddresses().stream()).toList();
    }

    @Override
    public List<FoundServer> find() {
        if (firstPort < 0) return List.of();
        List<FoundServer> found = new ArrayList<>();
        try (DatagramSocket socket = new DatagramSocket()) {
            socket.setBroadcast(true);
            for (int i = 0; i < ATTEMPTS; i++) {
                ask(socket);
                collect(socket, found);
            }
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "Search interrupted", ex);
        }
        found.sort(ORDER);
        return List.copyOf(found);
    }

    private void ask(DatagramSocket socket) {
        byte[] question = DiscoveryPacket.question();
        for (InetAddress target : targets.get()) {
            for (int port = firstPort; port < firstPort + DiscoveryPacket.PORTS; port++) {
                try {
                    socket.send(new DatagramPacket(question, question.length, target, port));
                } catch (IOException ex) {
                    // the other networks can still work
                    LOGGER.log(Level.FINE, ex, () -> "Nobody asked on " + target);
                }
            }
        }
    }

    private static void collect(DatagramSocket socket, List<FoundServer> found) throws IOException {
        long end = System.nanoTime() + ATTEMPT_NANOS;
        try {
            for (long left = ATTEMPT_NANOS; left > 0; left = end - System.nanoTime()) {
                socket.setSoTimeout((int) Math.max(1, TimeUnit.NANOSECONDS.toMillis(left)));
                DatagramPacket packet = DiscoveryPacket.empty();
                socket.receive(packet);
                DiscoveryPacket.readAnswer(packet, senderOf(packet)).ifPresent(server -> add(server, found));
            }
        } catch (SocketTimeoutException _) {
            // the time for the answers is over
        }
    }

    /**
     * A server of this computer answers from each of its addresses, they become one.
     */
    private static InetAddress senderOf(DatagramPacket packet) {
        InetAddress sender = packet.getAddress();
        return LocalNetwork.isThisComputer(sender) ? InetAddress.getLoopbackAddress() : sender;
    }

    private static void add(FoundServer server, List<FoundServer> found) {
        found.removeIf(server::isSameServer);
        if (found.size() < MAX_SERVERS) found.add(server);
    }
}
