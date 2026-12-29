package it.polimi.se2018.network.server.web;

import it.polimi.se2018.network.LocalNetwork;
import it.polimi.se2018.network.server.PrincipalServer;
import it.polimi.se2018.network.server.TcpServer;
import it.polimi.se2018.web.JsonWriter;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.InetAddress;
import java.net.Socket;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.regex.Pattern;

/**
 * Entrance for the browsers: on the same port there are the page and the WebSocket used by the page to play.
 * Any site opened on a computer of the network could try to call this port, so only the page served from here can play.
 */
public class WebServer extends TcpServer {
    private static final Logger LOGGER = Logger.getLogger(WebServer.class.getName());

    private static final Duration REQUEST_TIME = Duration.ofSeconds(10);
    private static final Duration RESPONSE_TIME = Duration.ofSeconds(60);
    private static final int MAX_CONNECTIONS = 200;
    // the players that come through the bridge share the address of this computer
    private static final int MAX_CONNECTIONS_PER_ADDRESS = 50;
    // a site can give its name to the address of this computer, but it can't own a number
    private static final Pattern NUMERIC_HOST = Pattern.compile("\\d{1,3}(\\.\\d{1,3}){3}|\\[[0-9a-f:.]+]");

    private static final Pattern INVITE_LINK = Pattern.compile("https?://[\\w.:/-]{1,100}#s=[\\w-]{1,100}");

    private final String name;
    private final String address;
    private volatile Invite invite;
    private final ConnectionLimit limit = new ConnectionLimit(MAX_CONNECTIONS, MAX_CONNECTIONS_PER_ADDRESS);

    /**
     * @param port    port to open, 0 to take a free one.
     * @param name    name of this computer.
     * @param address address of this computer for the others.
     */
    public WebServer(PrincipalServer server, int port, String name, String address) {
        super(server, port);
        this.name = name;
        this.address = address;
    }

    /**
     * @return the address of the page for the other devices of the network.
     */
    public String getUrl() {
        return "http://" + address + ":" + getLocalPort();
    }

    /**
     * The hidden page of this computer gives its link calling /invite/token/link. Without the token nobody can put
     * there a link of his own.
     */
    public void awaitInvite(String token, Consumer<String> listener) {
        invite = new Invite("/invite/" + token + "/", listener);
    }

    private record Invite(String path, Consumer<String> listener) {
    }

    private WebResponse receiveInvite(String path) {
        Invite awaited = invite;
        if (awaited == null || !path.startsWith(awaited.path())) return WebResponse.text("403 Forbidden", "Invito non atteso.");
        String link;
        try {
            link = URLDecoder.decode(path.substring(awaited.path().length()), StandardCharsets.UTF_8);
        } catch (IllegalArgumentException _) {
            return WebResponse.text("400 Bad Request", "Invito non valido.");
        }
        if (!link.isEmpty() && !INVITE_LINK.matcher(link).matches()) return WebResponse.text("400 Bad Request", "Invito non valido.");
        invite = null;
        awaited.listener().accept(link);
        return WebResponse.json("{}");
    }

    @Override
    protected void serve(Socket socket) {
        InetAddress client = socket.getInetAddress();
        boolean entered = limit.enter(client);
        try (socket) {
            if (entered) answer(socket);
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "Browser gone", ex);
        } finally {
            if (entered) limit.leave(client);
        }
    }

    private void answer(Socket socket) throws IOException {
        socket.setTcpNoDelay(true);
        InputStream input = new BufferedInputStream(socket.getInputStream());
        WebRequest request = null;
        try (Deadline _ = new Deadline(socket, REQUEST_TIME)) {
            request = WebRequest.read(input);
        } catch (IllegalArgumentException ex) {
            LOGGER.log(Level.FINE, "Wrong request", ex);
        }
        if (request != null && isAllowedToPlay(request)) {
            openWebSocket(request, socket);
            new WebPlayer(socket, input, server).run();
            return;
        }
        try (Deadline _ = new Deadline(socket, RESPONSE_TIME)) {
            boolean withBody = request == null || !request.method().equals("HEAD");
            respond(request).write(socket.getOutputStream(), withBody);
        }
    }

    private WebResponse respond(WebRequest request) throws IOException {
        if (request == null) return WebResponse.text("400 Bad Request", "Richiesta non valida.");
        if (!isThisServer(request.header("host"))) return WebResponse.text("403 Forbidden", "Indirizzo non valido.");
        if (!request.method().equals("GET") && !request.method().equals("HEAD"))
            return WebResponse.text("405 Method Not Allowed", "Richiesta non valida.");
        if (request.path().startsWith("/invite/")) return receiveInvite(request.path());
        return switch (request.path()) {
            case "/play" -> WebResponse.text("403 Forbidden", "Si gioca solo dalla pagina di questo server.");
            case "/server.json" -> WebResponse.json(JsonWriter.write(Map.of("name", name, "url", getUrl() + "/")));
            default -> PageFiles.get(request.path());
        };
    }

    //------------------------------------------------------------------------------------------------------------------
    // WEBSOCKET
    //------------------------------------------------------------------------------------------------------------------

    private static boolean isThisServer(String hostAndPort) {
        String host = hostAndPort.toLowerCase(Locale.ROOT).replaceFirst(":\\d+$", "");
        String computer = LocalNetwork.computerName().toLowerCase(Locale.ROOT);
        return NUMERIC_HOST.matcher(host).matches() || host.equals("localhost") || host.equals(computer)
                || host.equals(computer + ".local");
    }

    private static boolean isAllowedToPlay(WebRequest request) {
        String host = request.header("host");
        return request.path().equals("/play") && request.method().equals("GET")
                && isThisServer(host) && request.header("origin").equalsIgnoreCase("http://" + host)
                && request.header("upgrade").equalsIgnoreCase("websocket")
                && request.header("connection").toLowerCase(Locale.ROOT).contains("upgrade")
                && request.header("sec-websocket-version").equals("13")
                && !request.header("sec-websocket-key").isEmpty();
    }

    private static void openWebSocket(WebRequest request, Socket socket) throws IOException {
        String answer = "HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                + "Sec-WebSocket-Accept: " + WebSocketChannel.accept(request.header("sec-websocket-key")) + "\r\n\r\n";
        socket.getOutputStream().write(answer.getBytes(StandardCharsets.US_ASCII));
        socket.getOutputStream().flush();
    }
}
