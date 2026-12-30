package it.polimi.se2018.network;

import it.polimi.se2018.fair.Luck;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * Connects to the server as the web page does, with a true WebSocket.
 */
public class PageClient implements WebSocket.Listener {
    private static final long TIMEOUT_SECONDS = 30;
    private static final Map<String, Object> CLOSED = Map.of("t", "closed");

    private final BlockingQueue<Map<?, ?>> messages = new LinkedBlockingQueue<>();
    private final StringBuilder partial = new StringBuilder();
    private final WebSocket socket;

    PageClient(int port) {
        socket = HttpClient.newHttpClient().newWebSocketBuilder().header("Origin", "http://localhost:" + port)
                .buildAsync(URI.create("ws://localhost:" + port + "/play"), this).join();
    }

    public static PageClient enter(int port, String name, String token) {
        PageClient page = new PageClient(port);
        page.hello(name, token);
        return page;
    }

    void hello(String name, String token) {
        send("{\"t\":\"hello\",\"name\":\"" + name + "\",\"token\":\"" + token + "\"}");
    }

    void send(String text) {
        socket.sendText(text, true).join();
    }

    void leave() {
        socket.abort();
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        partial.append(data);
        if (last) {
            try {
                Map<?, ?> message = (Map<?, ?>) new JSONParser().parse(partial.toString());
                messages.add(message);
                if ("deal".equals(message.get("t"))) webSocket.sendText("{\"t\":\"luck\",\"number\":\"" + Luck.newNumber() + "\"}", true);
            } catch (ParseException ex) {
                throw new IllegalStateException(ex);
            }
            partial.setLength(0);
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        messages.add(CLOSED);
        return null;
    }

    Map<?, ?> next() {
        try {
            Map<?, ?> message = messages.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertNotNull(message, "No message");
            return message;
        } catch (InterruptedException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public Map<?, ?> await(String type) {
        Map<?, ?> message = next();
        while (!type.equals(message.get("t"))) message = next();
        return message;
    }

    Map<?, ?> awaitView(Predicate<Map<?, ?>> condition) {
        while (true) {
            Map<?, ?> view = (Map<?, ?>) await("view").get("view");
            if (condition.test(view)) return view;
        }
    }

    Map<?, ?> awaitPhase(String phase) {
        return awaitView(view -> view.get("phase").equals(phase));
    }
}
