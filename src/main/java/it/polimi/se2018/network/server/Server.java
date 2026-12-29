package it.polimi.se2018.network.server;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.network.server.room.GameRoom;
import it.polimi.se2018.network.server.room.RoomSettings;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Gives a name and a room to the players. Many games can run at the same time, only one room is waiting for players.
 * Order of the locks: server, room, controller. The controller never waits for the other two.
 *
 * @author Luca Genoni
 */
public class Server implements PrincipalServer {
    private static final Logger LOGGER = Logger.getLogger(Server.class.getName());

    private final RoomSettings settings;
    private final List<AbstractServer> subServers = new CopyOnWriteArrayList<>();
    private final Set<RemotePlayer> connections = ConcurrentHashMap.newKeySet();
    // who waits or plays, even if disconnected during the game
    private final Map<String, RemotePlayer> players = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private GameRoom waitingRoom;
    private int roomCounter;
    private volatile boolean stopped;

    public Server(RoomSettings settings) {
        this.settings = settings;
        waitingRoom = newRoom();
    }

    private GameRoom newRoom() {
        return new GameRoom(roomCounter++, this, settings);
    }

    /**
     * Opens an entrance for the clients.
     */
    public void start(AbstractServer subServer) throws ServerStartException {
        subServer.startServer();
        subServers.add(subServer);
    }

    /**
     * Closes the entrances and all the connections.
     */
    public void stopServer() {
        stopped = true;
        subServers.forEach(AbstractServer::stopServer);
        connections.forEach(RemotePlayer::disconnect);
    }

    /**
     * @return how many players wait for the next game to start.
     */
    public synchronized int getWaitingPlayers() {
        return waitingRoom.isStarted() ? 0 : waitingRoom.getPlayers().size();
    }

    /**
     * @return true if someone waits or plays.
     */
    public synchronized boolean hasPlayers() {
        return players.values().stream().anyMatch(RemotePlayer::isOnline);
    }

    @Override
    public void connected(RemotePlayer player) {
        connections.add(player);
        if (stopped) player.disconnect();
    }

    @Override
    public synchronized void disconnected(RemotePlayer player) {
        connections.remove(player);
        GameRoom room = player.getRoom();
        if (room != null && !room.playerDown(player)) release(player);
    }

    @Override
    public synchronized void endGame(GameRoom room) {
        room.getPlayers().forEach(this::release);
    }

    private void release(RemotePlayer player) {
        if (player.getNickname() != null) players.remove(player.getNickname(), player);
        player.setNickname(null);
        player.setRoom(null);
    }

    //------------------------------------------------------------------------------------------------------------------
    // LOGIN
    //------------------------------------------------------------------------------------------------------------------

    @Override
    public synchronized void login(RemotePlayer player, String requestedName) {
        GameRoom room = player.getRoom();
        if (room != null && room.isOver()) endGame(room);
        if (!player.isOnline() || player.getRoom() != null) return;
        RemotePlayer sameAsBefore = previousConnectionOf(player);
        if (sameAsBefore != null) {
            comeBack(sameAsBefore, player);
            return;
        }
        String nickname = Nicknames.normalize(requestedName, players::containsKey);
        String problem = Nicknames.problemOf(nickname);
        if (problem != null) {
            refuse(player, nickname, problem);
            return;
        }
        RemotePlayer previous = previousOwnerOf(nickname);
        if (previous == null) enterWaitingRoom(player, nickname);
        else if (previous.isOnline() || !previous.isPlaceOpen()) refuse(player, nickname, Nicknames.TAKEN);
        else comeBack(previous, player);
    }

    /**
     * The old connection is closed. In the waiting room it also leaves its place, and the player enters again.
     *
     * @return the connection of the same player in a game not finished, null if there is none.
     */
    private RemotePlayer previousConnectionOf(RemotePlayer player) {
        RemotePlayer previous = players.values().stream().filter(player::isSamePlayer).findFirst().orElse(null);
        if (previous == null) return null;
        String nickname = previous.getNickname();
        previous.giveWay();
        return previousOwnerOf(nickname);
    }

    /**
     * @return who has the name in a game not finished or in the waiting room, null if the name is free.
     */
    private RemotePlayer previousOwnerOf(String nickname) {
        RemotePlayer previous = players.get(nickname);
        if (previous == null) return null;
        // the notice of the disconnection can still be on its way
        if (!previous.isOnline()) disconnected(previous);
        if (previous.getRoom() != null && previous.getRoom().isOver()) endGame(previous.getRoom());
        return players.get(nickname);
    }

    private void enterWaitingRoom(RemotePlayer player, String nickname) {
        player.setNickname(nickname);
        players.put(nickname, player);
        // before entering, because the entrance can start the game
        respond(player, nickname, new LoginResponse(true, "Login effettuato", true));
        while (!waitingRoom.addRemotePlayer(player)) waitingRoom = newRoom();
        LOGGER.log(Level.INFO, "{0} is in the room {1}", new Object[]{nickname, waitingRoom.getId()});
    }

    private void comeBack(RemotePlayer previous, RemotePlayer player) {
        GameRoom room = previous.getRoom();
        String nickname = previous.getNickname();
        player.setNickname(nickname);
        players.put(nickname, player);
        respond(player, nickname, new LoginResponse(true, "Sei rientrato nella partita", false));
        room.reLogin(previous, player);
        if (room.isOver()) {
            // it ended in this very moment
            endGame(room);
            enterWaitingRoom(player, nickname);
            return;
        }
        LOGGER.log(Level.INFO, "{0} is back in the room {1}", new Object[]{nickname, room.getId()});
    }

    private static void refuse(RemotePlayer player, String nickname, String cause) {
        String shown = nickname.substring(0, Math.min(nickname.length(), Nicknames.MAX_LENGTH));
        respond(player, shown, new LoginResponse(false, cause, false));
    }

    private static void respond(RemotePlayer player, String nickname, LoginResponse response) {
        response.setNickname(nickname);
        player.sendEventToView(response);
    }
}
