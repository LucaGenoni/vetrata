package it.polimi.se2018.network.server.web;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LuckAnswer;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.StartRequest;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.ViewVisitor;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameProof;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LuckRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.TableCheck;
import it.polimi.se2018.network.server.PrincipalServer;
import it.polimi.se2018.network.server.RemotePlayer;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.web.ActionReader;
import it.polimi.se2018.web.JsonWriter;
import it.polimi.se2018.web.Seat;
import it.polimi.se2018.web.ViewWriter;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.io.IOException;
import java.io.InputStream;
import java.net.Socket;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Player connected with a browser, that receives the whole view of the game at every change.
 * What the player knows is changed only by the thread that sends, so the moves pass through its queue too: each one is
 * between two steps that surround the answers of the game.
 */
public class WebPlayer extends RemotePlayer implements Runnable {
    private static final Logger LOGGER = Logger.getLogger(WebPlayer.class.getName());

    private static final int MAX_MESSAGE_BYTES = 1000;
    private static final int MIN_TOKEN = 16;
    private static final int MAX_TOKEN = 100;
    // the page is never silent for so long, it sends a signal every few seconds
    private static final int SILENCE_TIMEOUT = 15_000;
    private static final int PROOF_PART = 30_000; // characters, as in docs/fair.mjs
    private static final String PING = "{\"t\":\"ping\"}";
    private static final String REPLACED = "Il tuo posto è stato ripreso da un'altra pagina.";

    private final PrincipalServer server;
    private final Socket socket;
    private final WebSocketChannel channel;
    private final PlayerSeat seat = new PlayerSeat();
    private volatile String token = "";
    private volatile String lastMessage;
    private String commit; // only for the thread that sends

    /**
     * Something to do in the thread that sends, in order with the events of the game.
     */
    private static class Step extends EventClient {
        private final transient Runnable action;

        Step(Runnable action) {
            this.action = action;
        }

        @Override
        public void acceptGeneric(ViewVisitor visitor) {
            action.run();
        }
    }

    /**
     * The seat of this player, that starts again at every login.
     */
    private static class PlayerSeat extends Seat {
        private String name;
        private String refusal;
        private boolean welcomed;

        @Override
        public void visit(LoginResponse event) {
            if (!event.isLoginSuccessFull()) {
                refusal = event.getCause();
                return;
            }
            setState(new GameState());
            name = event.getNickname();
            welcomed = false;
        }

        /**
         * @return the view of the player, null if the room has not said yet who is there.
         */
        private ViewWriter view() {
            boolean dealt = !state.getPlayers().isEmpty();
            List<String> waiting = state.getLobby();
            if (name == null || !dealt && !waiting.contains(name)) return null;
            Integer secondsLeft = state.getSecondsLeft().isPresent() ? state.getSecondsLeft().getAsInt() : null;
            GameState shown = dealt ? state : lobby(waiting.indexOf(name), waiting.toArray(String[]::new));
            return new ViewWriter(shown, dealt, secondsLeft);
        }
    }

    WebPlayer(Socket socket, InputStream input, PrincipalServer server) throws IOException {
        super(server);
        this.server = server;
        this.socket = socket;
        channel = new WebSocketChannel(socket, input, MAX_MESSAGE_BYTES);
    }

    //------------------------------------------------------------------------------------------------------------------
    // FROM THE PAGE
    //------------------------------------------------------------------------------------------------------------------

    /**
     * Reads the messages of the page until the connection falls.
     */
    @Override
    public void run() {
        server.connected(this);
        try {
            socket.setSoTimeout(SILENCE_TIMEOUT);
            startSending();
            for (String text = channel.read(); text != null && isOnline(); text = channel.read()) receiveMessage(text);
            channel.finish(WebSocketChannel.NORMAL);
        } catch (WebSocketException ex) {
            LOGGER.log(Level.FINE, "Wrong use of the WebSocket", ex);
            finishBecauseOf(ex);
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "WebSocket closed", ex);
        } finally {
            disconnect();
        }
    }

    private void finishBecauseOf(WebSocketException error) {
        try {
            channel.finish(error.getCloseCode());
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "Closed without a goodbye", ex);
        }
    }

    /**
     * What is not a message of the page is ignored.
     */
    private void receiveMessage(String text) {
        try {
            if (!(new JSONParser().parse(text) instanceof Map<?, ?> message)) return;
            if ("hello".equals(message.get("t"))) login(message.get("name"), message.get("token"));
            else if ("luck".equals(message.get("t"))) receive(new LuckAnswer(String.valueOf(message.get("number"))));
            else if ("start".equals(message.get("t"))) receive(new StartRequest());
            else if ("action".equals(message.get("t"))) move(message.get("action"));
        } catch (ParseException | NumberFormatException ex) {
            LOGGER.log(Level.FINE, "Not a message", ex);
        }
    }

    private void login(Object name, Object newToken) {
        if (getRoom() != null || !(newToken instanceof String key)) return;
        if (key.length() < MIN_TOKEN || key.length() > MAX_TOKEN) return;
        token = key;
        receive(new LoginRequest(name instanceof String text ? text : ""));
    }

    private void move(Object action) {
        try {
            EventController event = ActionReader.readParsed(action);
            sendEventToView(new Step(seat::startMove));
            receive(event);
            sendEventToView(new Step(seat::endMove));
        } catch (IllegalArgumentException ex) {
            sendEventToView(new Step(() -> seat.refuse(ex.getMessage())));
        }
    }

    //------------------------------------------------------------------------------------------------------------------
    // PLACE IN THE GAME
    //------------------------------------------------------------------------------------------------------------------

    /**
     * The token is known only by the page of this player, so it is worth more than the name.
     */
    @Override
    protected boolean isSamePlayer(RemotePlayer other) {
        return other instanceof WebPlayer player && player.token.equals(token);
    }

    @Override
    protected boolean isPlaceOpen() {
        return false;
    }

    @Override
    protected void giveWay() {
        lastMessage = message("refused", "text", REPLACED);
        super.giveWay();
    }

    //------------------------------------------------------------------------------------------------------------------
    // TO THE PAGE
    //------------------------------------------------------------------------------------------------------------------

    @Override
    protected void deliver(EventClient event) throws IOException {
        switch (event) {
            case Step step -> step.acceptGeneric(seat);
            case LuckRequest request -> commit = request.getCommit();
            case GameProof proof -> {
                flush();
                sendProof(proof.getJson());
            }
            case TableCheck _ -> {
                seat.receive(event);
                // before anything else changes the table
                flush();
            }
            default -> seat.receive(event);
        }
    }

    private void sendProof(String json) throws IOException {
        int parts = (json.length() + PROOF_PART - 1) / PROOF_PART;
        for (int i = 0; i < parts; i++) {
            String text = json.substring(i * PROOF_PART, Math.min(json.length(), (i + 1) * PROOF_PART));
            channel.send(JsonWriter.write(Map.of("t", "proof", "part", i, "of", parts, "text", text)));
        }
    }

    /**
     * Many events make one change: the view leaves after the last one. It leaves even if it is the same as before,
     * because the page waits for the answer to a move.
     */
    @Override
    protected void flush() throws IOException {
        if (seat.refusal != null) {
            channel.send(message("refused", "text", seat.refusal));
            seat.refusal = null;
        }
        ViewWriter writer = seat.view();
        if (writer == null) return;
        if (!seat.welcomed) {
            seat.welcomed = true;
            channel.send(message("welcome", "seat", writer.state().getMe()));
        }
        channel.send("{\"t\":\"view\",\"view\":" + writer.write() + "}");
        writer.state().checkShown();
        if (commit != null) {
            // after the view of the waiting room, that for the page begins a new game
            channel.send(message("deal", "commit", commit));
            commit = null;
        }
    }

    private static String message(String type, String field, Object value) {
        return JsonWriter.write(Map.of("t", type, field, value));
    }

    @Override
    protected void checkConnection() throws IOException {
        channel.send(PING);
    }

    @Override
    protected void closeConnection() {
        channel.close(lastMessage);
    }
}
