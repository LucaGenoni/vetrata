package it.polimi.se2018.network.discovery;

import java.io.IOException;
import java.net.BindException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.util.function.IntSupplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Tells to who looks for a server that this one is here. It never speaks first.
 */
public class DiscoveryResponder implements AutoCloseable {
    private static final Logger LOGGER = Logger.getLogger(DiscoveryResponder.class.getName());

    private final DatagramSocket socket;
    private final String name;
    private final int socketPort;
    private final int rmiPort;
    private final IntSupplier waitingPlayers;

    /**
     * @param firstPort first port to try: the next ones are for the other servers of this computer.
     * @throws IOException if all the ports are taken.
     */
    public DiscoveryResponder(int firstPort, String name, int socketPort, int rmiPort, IntSupplier waitingPlayers)
            throws IOException {
        this.name = name;
        this.socketPort = socketPort;
        this.rmiPort = rmiPort;
        this.waitingPlayers = waitingPlayers;
        socket = open(firstPort);
        Thread.ofPlatform().name("Discovery").daemon().start(this::answerAll);
    }

    private static DatagramSocket open(int firstPort) throws IOException {
        for (int port = firstPort; port < firstPort + DiscoveryPacket.PORTS; port++) {
            try {
                return new DatagramSocket(port);
            } catch (BindException ex) {
                LOGGER.log(Level.FINE, "Discovery port taken", ex);
            }
        }
        throw new BindException("No free port for the discovery");
    }

    private void answerAll() {
        while (!socket.isClosed()) {
            DatagramPacket packet = DiscoveryPacket.empty();
            try {
                socket.receive(packet);
            } catch (IOException ex) {
                if (!socket.isClosed()) LOGGER.log(Level.WARNING, "The server is no longer in the lists", ex);
                return;
            }
            if (DiscoveryPacket.isQuestion(packet)) answer(packet);
        }
    }

    private void answer(DatagramPacket question) {
        byte[] answer = DiscoveryPacket.answer(name, socketPort, rmiPort, waitingPlayers.getAsInt());
        try {
            socket.send(new DatagramPacket(answer, answer.length, question.getSocketAddress()));
        } catch (IOException | IllegalArgumentException ex) {
            // the sender can be false, like the port 0
            LOGGER.log(Level.FINE, "Answer not sent", ex);
        }
    }

    @Override
    public void close() {
        socket.close();
    }
}
