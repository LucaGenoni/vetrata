package it.polimi.se2018.network.server;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.network.Settings;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.view.cli.CliParser;
import it.polimi.se2018.view.cli.CliQrCode;

import java.util.NoSuchElementException;
import java.util.concurrent.locks.LockSupport;

/**
 * Starts and stops the server from the terminal.
 *
 * @author Luca Genoni
 */
public class ServerConsole {
    private static final int FIRST_FREE_PORT = 1024;

    private final CliParser input = new CliParser();
    private final ConnectionSettings settings = ConnectionSettings.load();
    private String address = settings.ownAddress();
    private int rmiPort = settings.rmiPort();
    private int socketPort = settings.socketPort();
    private int webPort = settings.webPort();
    private int attempts = LocalServer.AUTOMATIC_PORTS;

    /**
     * An entrance of the server.
     */
    private interface Entrance {
        void start(int firstPort, int attempts) throws ServerStartException;
    }

    /**
     * Starts with the default address and ports.
     */
    public static void start() {
        new ServerConsole().run();
    }

    /**
     * Lets the user choose the address and the ports.
     */
    public static void ask() {
        ServerConsole console = new ServerConsole();
        console.askAddress();
        console.run();
    }

    private void run() {
        try (LocalServer server = new LocalServer(RoomSettings.of(Settings.load(RoomSettings.FILE)), address)) {
            start("RMI", server::startRmi, rmiPort);
            start("socket", server::startSocket, socketPort);
            start("web", server::startWeb, webPort);
            if (server.getRmiPort() + server.getSocketPort() + server.getWebPort() == 0) {
                System.out.println("Il server non ha ingressi aperti.");
                return;
            }
            System.out.println("\nServer avviato.");
            if (server.getRmiPort() + server.getSocketPort() > 0) printAddress(server, server.announce(settings.discoveryPort()));
            printPage(server);
            System.out.println("Digita 0 per spegnere il server.");
            waitForStop();
        }
    }

    private void printAddress(LocalServer server, boolean listed) {
        boolean alone = address.startsWith("127.");
        if (alone) System.out.println("Nessun indirizzo per gli altri dispositivi: si può giocare solo da questo computer.");
        else if (listed) System.out.println("Chi è nella stessa rete trova «" + server.getName()
                + "» nell'elenco dei server. Se non compare:");
        else System.out.println("Questo server non può comparire nell'elenco dei server. Per collegarsi:");
        System.out.println("  indirizzo    " + address);
        System.out.println("  porta        " + ports(server));
        if (!alone) System.out.println("Da questo computer va bene anche l'indirizzo localhost.");
    }

    private static String ports(LocalServer server) {
        if (server.getSocketPort() == 0) return server.getRmiPort() + " (RMI)";
        return server.getSocketPort() + " (socket)"
                + (server.getRmiPort() == 0 ? "" : " oppure " + server.getRmiPort() + " (RMI)");
    }

    private static void printPage(LocalServer server) {
        if (server.getWebPort() == 0) return;
        System.out.println("Dal browser di questo computer: http://localhost:" + server.getWebPort());
        String url = server.getPhoneUrl();
        if (url == null) return;
        System.out.println("Dal telefono, sulla stessa Wi-Fi: " + url);
        CliQrCode.print(url);
    }

    /**
     * Without a keyboard, for example in a service, the server runs until its process is stopped.
     */
    private void waitForStop() {
        try {
            input.parseInt(0);
        } catch (NoSuchElementException _) {
            LockSupport.park();
        }
    }

    private void askAddress() {
        System.out.print("Digita 0 per usare indirizzo e porte predefiniti, 1 per inserirli: ");
        if (input.parseInt(1) == 0) return;
        System.out.print("Inserisci l'IP di questo computer (Invio per " + address + "): ");
        String typed = input.parseIp();
        if (!typed.equals("0")) address = typed;
        rmiPort = askPort("RMI");
        socketPort = askPort("i socket");
        webPort = askPort("la pagina web");
        attempts = 1;
    }

    private int askPort(String use) {
        System.out.print("Inserisci la porta per " + use + ": ");
        return input.parsePort(FIRST_FREE_PORT);
    }

    /**
     * With the default settings a taken port is replaced by one of the next, otherwise the user can choose another one.
     */
    private void start(String name, Entrance entrance, int firstPort) {
        int port = firstPort;
        while (true) {
            try {
                entrance.start(port, attempts);
                return;
            } catch (ServerStartException ex) {
                System.out.println("Il server " + name + " non può essere avviato: " + ex.getMessage());
                System.out.print("Digita 0 per cambiare porta, 1 per rinunciare: ");
                if (input.parseInt(1) == 1) return;
                port = askPort(name);
            }
        }
    }
}
