package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GamePaused;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.Countdown;
import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.exception.gameboard_exception.CurrentPlayerException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyPlaceANewDiceException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyUseToolCardException;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectInitialWindowPatternCard;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectToolCard;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.UpdaterView;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.effect.DrawDice;
import it.polimi.se2018.model.effect.EffectGame;
import it.polimi.se2018.model.effect.InsertDice;
import it.polimi.se2018.utils.Timer;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.Queue;
import java.util.Random;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/**
 * Runs a game: receives the events of the players, checks whose turn it is and answers with the next request.
 * The events can arrive from any thread, they are handled one at a time.
 *
 * @author Matteo Formentin
 * @author Luca Genoni
 */
public class Controller implements ControllerVisitor {
    private final GameBoard gameBoard;
    private final UpdaterView updaterView;
    private final GameListener listener;
    private final Timer timer;
    private final GameTimes times;
    private final int numberOfPlayers;
    private final boolean[] online;
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private boolean running;
    private boolean ended;
    private boolean paused;
    private int turnCounter;
    private Move move;

    /**
     * @param names     names of the players.
     * @param listener  receives the events for the players.
     * @param timer     countdown of the game.
     */
    public Controller(String[] names, GameListener listener, Timer timer, GameTimes times) {
        this(names, listener, timer, times, new Random(), List.of());
    }

    /**
     * @param customWindows windows to add to the ones of the game.
     */
    public Controller(String[] names, GameListener listener, Timer timer, GameTimes times, Random random,
                      List<WindowPatternCard> customWindows) {
        this.listener = listener;
        this.timer = timer;
        this.times = times;
        numberOfPlayers = names.length;
        online = new boolean[numberOfPlayers];
        Arrays.fill(online, true);
        gameBoard = new GameBoard(names, random, customWindows);
        updaterView = new UpdaterView(gameBoard, listener);
    }

    GameBoard getGameBoard() {
        return gameBoard;
    }

    // ---- requests from the outside

    /**
     * Deals the cards and asks everyone to choose a window.
     */
    public void startController() {
        execute(() -> {
            gameBoard.startGame(updaterView);
            updaterView.updateInfoStart();
            sendToAll(i -> new StartGame());
            sendToAll(i -> new ShowAllCards());
            startTimer(times.turn(), this::chooseMissingWindows);
            sendToAll(i -> new SelectInitialWindowPatternCard());
        });
    }

    public void sendEventToController(EventController event) {
        execute(() -> {
            if (!paused) event.acceptInGame(this);
        });
    }

    /**
     * The player is disconnected: the others go on without waiting, but a player alone waits for a return.
     * If everyone is gone the game waits for the same time, then it ends.
     */
    public void playerDown(int index) {
        execute(() -> {
            if (!online[index]) return;
            online[index] = false;
            if (paused) return;
            if (playersOnline().count() <= 1) pause();
            else if (!gameBoard.isEveryWindowSet()) chooseWindow(index);
            else if (index == gameBoard.getIndexCurrentPlayer()) endTurn();
        });
    }

    /**
     * The player is back: receives the state of the game and plays again when the turn comes.
     */
    public void playerUp(int index) {
        execute(() -> {
            online[index] = true;
            updaterView.updateInfoReLogin(index);
            send(index, new StartGame());
            if (gameBoard.isEveryWindowSet()) send(index, new InitialEnded());
            if (paused && playersOnline().count() > 1) {
                resume();
                return;
            }
            send(index, new Countdown(timer.getTimeLeft()));
            if (paused) send(index, new GamePaused());
            else if (gameBoard.isEveryWindowSet()) send(index, new WaitYourTurn(gameBoard.getIndexCurrentPlayer()));
        });
    }

    // ---- waiting for a return

    private void pause() {
        paused = true;
        try {
            stopMove();
        } catch (GameException ex) {
            throw new IllegalStateException(ex);
        }
        startTimer(times.comeBack(), this::winBecauseOfDisconnection);
        sendToAll(i -> new GamePaused());
    }

    /**
     * The turn, or the choice of the windows, starts again from the beginning.
     */
    private void resume() {
        paused = false;
        if (gameBoard.isEveryWindowSet()) {
            beginTurn();
            return;
        }
        startTimer(times.turn(), this::chooseMissingWindows);
        playersOnline().filter(i -> !hasWindow(i)).forEach(i -> send(i, new SelectInitialWindowPatternCard()));
        IntStream.range(0, numberOfPlayers).filter(i -> !online[i]).forEach(this::chooseWindow);
    }

    private boolean hasWindow(int player) {
        return gameBoard.getPlayer(player).getPlayerWindowPattern() != null;
    }

    /**
     * Starts the countdown and shows it to everyone. What was meant for the previous one is no longer valid.
     */
    private void startTimer(Duration length, Runnable onExpired) {
        int thisTurn = ++turnCounter;
        timer.start(length, () -> execute(() -> {
            if (thisTurn == turnCounter) onExpired.run();
        }));
        sendToAll(i -> new Countdown(timer.getTimeLeft()));
    }

    /**
     * Runs the tasks one at a time and in order. A task can cause another one, for example when sending an event finds
     * out that a player is gone: it waits for the end of the first.
     */
    private synchronized void execute(Runnable task) {
        if (ended) return;
        tasks.add(task);
        if (running) return;
        running = true;
        try {
            while (!tasks.isEmpty() && !ended) tasks.remove().run();
        } finally {
            tasks.clear();
            running = false;
        }
    }

    // ---- answers to the players

    private void send(int player, EventClient event) {
        event.setPlayerId(player);
        listener.sendEventToView(event);
    }

    private void sendToAll(IntFunction<EventClient> event) {
        IntStream.range(0, numberOfPlayers).forEach(i -> send(i, event.apply(i)));
    }

    private void sendError(int player, GameException ex, boolean showMenuTurn) {
        send(player, new MessageError(ex.getMessage(), showMenuTurn));
    }

    private IntStream playersOnline() {
        return IntStream.range(0, numberOfPlayers).filter(i -> online[i]);
    }

    // ---- choice of the window

    @Override
    public void visit(ControllerSelectInitialWindowPatternCard event) {
        int player = event.getPlayerId();
        boolean alreadyChosen = hasWindow(player);
        try {
            setWindow(player, event.getSelectedIndex());
        } catch (GameException ex) {
            send(player, new MessageError(ex.getMessage(), false));
            if (!alreadyChosen) send(player, new SelectInitialWindowPatternCard());
        }
    }

    private void setWindow(int player, int index) throws GameException {
        gameBoard.setWindowOfPlayer(player, index);
        send(player, new MessageOk("Hai scelto la tua vetrata", false));
        if (!gameBoard.isEveryWindowSet()) return;
        sendToAll(i -> new InitialEnded());
        beginTurn();
    }

    /**
     * Chooses the first window for who is disconnected or didn't choose in time.
     */
    private void chooseWindow(int player) {
        if (hasWindow(player)) return;
        try {
            setWindow(player, 0);
        } catch (GameException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private void chooseMissingWindows() {
        IntStream.range(0, numberOfPlayers).forEach(this::chooseWindow);
    }

    // ---- turns

    private void beginTurn() {
        int current = gameBoard.getIndexCurrentPlayer();
        if (!online[current]) {
            endTurn();
            return;
        }
        startTimer(times.turn(), this::turnExpired);
        for (int i = 0; i < numberOfPlayers; i++) if (i != current) send(i, new WaitYourTurn(current));
        send(current, new StartPlayerTurn(turnCounter));
    }

    private void turnExpired() {
        send(gameBoard.getIndexCurrentPlayer(), new MoveTimeoutExpired());
        endTurn();
    }

    private void endTurn() {
        try {
            stopMove();
            gameBoard.nextPlayer(gameBoard.getIndexCurrentPlayer());
        } catch (GameException ex) {
            throw new IllegalStateException(ex);
        }
        if (gameBoard.isOver()) endGame();
        else beginTurn();
    }

    private void winBecauseOfDisconnection() {
        gameBoard.stopGame();
        playersOnline().forEach(i ->
                send(i, new MessageOk("Sei l'ultimo giocatore connesso: hai vinto!", false)));
        endGame();
    }

    private void endGame() {
        ended = true;
        timer.stop();
        sendToAll(i -> new EndGame());
        listener.gameEnded();
    }

    /**
     * A move made in a turn that is over is ignored: the player already knows that the time has expired.
     *
     * @return true if the player can move, otherwise the player is told to wait.
     */
    private boolean isInTurn(EventController event) {
        if (gameBoard.isStopGame()) return false;
        if (event.getPlayerId() != gameBoard.getIndexCurrentPlayer()) {
            sendError(event.getPlayerId(), new CurrentPlayerException(), false);
            return false;
        }
        return event.getTurn() == 0 || event.getTurn() == turnCounter;
    }

    @Override
    public void visit(ControllerEndTurn event) {
        if (isInTurn(event)) endTurn();
    }

    // ---- moves

    @Override
    public void visit(ControllerMoveDrawAndPlaceDie event) {
        int index = event.getPlayerId();
        if (!isInTurn(event)) return;
        try {
            stopMove();
            Player player = gameBoard.getPlayer(index);
            if (player.isHasPlaceANewDice()) throw new AlreadyPlaceANewDiceException();
            EffectGame place = new InsertDice(true, true, true);
            List<EffectGame> effects = player.isHasDrawNewDice() ? List.of(place) : List.of(new DrawDice(), place);
            startMove(index, effects, false);
        } catch (GameException ex) {
            sendError(index, ex, true);
        }
    }

    @Override
    public void visit(ControllerMoveUseToolCard event) {
        int index = event.getPlayerId();
        if (!isInTurn(event)) return;
        try {
            stopMove();
            if (gameBoard.getPlayer(index).isHasUsedToolCard()) throw new AlreadyUseToolCardException();
            send(index, new SelectToolCard());
        } catch (GameException ex) {
            sendError(index, ex, true);
        }
    }

    @Override
    public void visit(ControllerSelectToolCard event) {
        int index = event.getPlayerId();
        if (!isInTurn(event)) return;
        try {
            stopMove();
            ToolCard card = gameBoard.useToolCard(index, event.getIndexToolCard());
            startMove(index, card.createEffects(gameBoard.getPlayer(index)), card.isRepeatable());
        } catch (GameException ex) {
            sendError(index, ex, true);
        }
    }

    /**
     * The player answers the last request.
     */
    @Override
    public void visit(ControllerInfoEffect event) {
        int index = event.getPlayerId();
        if (!isInTurn(event) || move == null) return;
        try {
            move.answer(event.getInfo());
        } catch (GameException ex) {
            sendError(index, ex, false);
        }
        continueMove(index);
    }

    /**
     * The player doesn't want to complete the move.
     */
    @Override
    public void visit(ControllerUndoDiceInsert event) {
        int index = event.getPlayerId();
        if (!isInTurn(event)) return;
        try {
            stopMove();
            send(index, new MessageOk("Mossa interrotta", true));
        } catch (GameException ex) {
            sendError(index, ex, true);
        }
    }

    private void startMove(int player, List<EffectGame> effects, boolean keepsPlacedDice) {
        move = new Move(gameBoard, player, effects, keepsPlacedDice);
        continueMove(player);
    }

    private void continueMove(int player) {
        try {
            EventClient request = move.advance();
            if (request != null) {
                send(player, request);
                return;
            }
            move = null;
            send(player, new MessageOk("Mossa conclusa", true));
        } catch (GameException ex) {
            move = null;
            sendError(player, ex, true);
        }
    }

    private void stopMove() throws GameException {
        if (move == null) return;
        Move stopped = move;
        move = null;
        stopped.undo();
    }
}
