package it.polimi.se2018.controller;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.exception.gameboard_exception.CurrentPlayerException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyPlaceANewDiceException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyUseToolCardException;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.Countdown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameBreak;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.TableCheck;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectInitialWindowPatternCard;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.SelectToolCard;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.GameRules;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.TableText;
import it.polimi.se2018.model.UpdaterView;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceStack;
import it.polimi.se2018.model.effect.DrawDice;
import it.polimi.se2018.model.effect.EffectGame;
import it.polimi.se2018.model.effect.InsertDice;
import it.polimi.se2018.model.effect.SpendDie;
import it.polimi.se2018.model.effect.UseToolCard;
import it.polimi.se2018.utils.Timer;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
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
    private static final Duration LONGEST_BREAK = Duration.ofMinutes(5);

    private final GameBoard gameBoard;
    private final UpdaterView updaterView;
    private final GameListener listener;
    private final Timer timer;
    private final GameTimes times;
    private final int numberOfPlayers;
    private final boolean[] online;
    private final boolean[] waitedInVain;
    private final Queue<Runnable> tasks = new ArrayDeque<>();
    private boolean running;
    private boolean ended;
    private int turnCounter;
    private Move move;
    /** What the current player can do out of a move. */
    private TurnOptions options;
    private final Deque<Move> doneMoves = new ArrayDeque<>();
    private int timerCounter;
    private int breakOwner = GameBreak.NOBODY;
    private Duration turnTime;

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
        this(names, listener, timer, times, random, customWindows, GameRules.forPlayers(names.length));
    }

    /**
     * @param rules of the mode that is played: in the solo mode there is no time limit and no break.
     */
    public Controller(String[] names, GameListener listener, Timer timer, GameTimes times, Random random,
                      List<WindowPatternCard> customWindows, GameRules rules) {
        this.listener = listener;
        this.timer = timer;
        this.times = times;
        numberOfPlayers = names.length;
        online = new boolean[numberOfPlayers];
        waitedInVain = new boolean[numberOfPlayers];
        Arrays.fill(online, true);
        gameBoard = new GameBoard(names, random, customWindows, rules);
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
            if (isOnBreak() && !(event instanceof ControllerBreak))
                sendError(event.getPlayerId(), new GameException("La partita è in pausa"), false);
            else event.acceptInGame(this);
        });
    }

    /**
     * The player is disconnected. The others go on: they wait only when the turn is of who is missing.
     */
    public void playerDown(int index) {
        execute(() -> {
            if (!online[index]) return;
            online[index] = false;
            if (isOnBreak() || !isTurnOf(index)) return;
            turnTime = timer.getTimeLeft();
            waitForReturn();
        });
    }

    /**
     * The player is back: receives the state of the game and, in his turn, goes on from where he was.
     */
    public void playerUp(int index) {
        execute(() -> {
            online[index] = true;
            waitedInVain[index] = false;
            updaterView.updateInfoReLogin(index);
            send(index, new StartGame());
            if (gameBoard.isEveryWindowSet()) send(index, new InitialEnded());
            if (!isOnBreak() && isTurnOf(index)) {
                startTimer(turnTime, this::turnExpired);
                askMove();
                return;
            }
            send(index, new Countdown(timer.getTimeLeft()));
            if (isOnBreak()) send(index, new GameBreak(breakOwner));
            else if (gameBoard.isEveryWindowSet()) send(index, new WaitYourTurn(gameBoard.getIndexCurrentPlayer()));
            else if (!hasWindow(index)) send(index, new SelectInitialWindowPatternCard());
        });
    }

    private boolean isTurnOf(int player) {
        return gameBoard.isEveryWindowSet() && player == gameBoard.getIndexCurrentPlayer();
    }

    // ---- waiting for a return

    private void waitForReturn() {
        startTimer(times.comeBack(), this::stopWaiting);
        int current = gameBoard.getIndexCurrentPlayer();
        sendToAll(_ -> new WaitYourTurn(current));
    }

    /**
     * The turn passes, and the next ones pass at once until the player comes back. Who has waited in vain for all the
     * others wins.
     */
    private void stopWaiting() {
        waitedInVain[gameBoard.getIndexCurrentPlayer()] = true;
        boolean nobodyElse = IntStream.range(0, numberOfPlayers).allMatch(i -> online[i] || waitedInVain[i]);
        if (nobodyElse && playersOnline().count() <= 1) winBecauseOfDisconnection();
        else endTurn();
    }

    private void askWindows(Duration time) {
        startTimer(time, this::chooseMissingWindows);
        playersOnline().filter(i -> !hasWindow(i)).forEach(i -> send(i, new SelectInitialWindowPatternCard()));
    }

    // ---- breaks

    private boolean isOnBreak() {
        return breakOwner != GameBreak.NOBODY;
    }

    @Override
    public void visit(ControllerBreak event) {
        int player = event.getPlayerId();
        if (gameBoard.getRules().solo()) sendError(player, new GameException("In solitario non serve la pausa"), false);
        else if (event.isStart() && !isOnBreak()) startBreak(player);
        else if (!event.isStart() && breakOwner == player) endBreak();
        else sendError(player, new GameException(event.isStart() ? "La partita è già in pausa"
                : "La partita riprende quando lo decide chi l'ha messa in pausa"), false);
    }

    /**
     * Stops the time of the turn. Who asks for the break can also lose the connection, as a phone does when it is put
     * down: until the end of the break nobody notices.
     */
    private void startBreak(int player) {
        if (!gameBoard.isEveryWindowSet() || online[gameBoard.getIndexCurrentPlayer()]) turnTime = timer.getTimeLeft();
        breakOwner = player;
        startTimer(LONGEST_BREAK, this::endBreak);
        sendToAll(_ -> new GameBreak(player));
    }

    /**
     * Everything goes on from where it was, for who is still there.
     */
    private void endBreak() {
        breakOwner = GameBreak.NOBODY;
        sendToAll(_ -> new GameBreak(GameBreak.NOBODY));
        if (gameBoard.isEveryWindowSet()) playTurn();
        else askWindows(turnTime);
    }

    private boolean hasWindow(int player) {
        return gameBoard.getPlayer(player).getPlayerWindowPattern() != null;
    }

    /**
     * Starts the countdown and shows it to everyone. What was meant for the previous one is no longer valid.
     */
    private void startTimer(Duration length, Runnable onExpired) {
        if (gameBoard.getRules().solo()) return; // who plays alone has all the time needed
        int thisTimer = ++timerCounter;
        timer.start(length, () -> execute(() -> {
            if (thisTimer == timerCounter) onExpired.run();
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
        turnCounter++;
        turnTime = times.turn();
        if (gameBoard.getCurrentTurn() == 1) checkTable();
        playTurn();
    }

    /**
     * The turn begins, or goes on after a break.
     */
    private void playTurn() {
        int current = gameBoard.getIndexCurrentPlayer();
        if (waitedInVain[current]) endTurn();
        else if (online[current]) {
            startTimer(turnTime, this::turnExpired);
            askMove();
        } else waitForReturn();
    }

    /**
     * Tells everyone whose turn it is. A move already begun goes on from its last question.
     */
    private void askMove() {
        int current = gameBoard.getIndexCurrentPlayer();
        for (int i = 0; i < numberOfPlayers; i++) if (i != current) send(i, new WaitYourTurn(current));
        sendOptions();
        send(current, new StartPlayerTurn(turnCounter));
        if (move != null) continueMove(current);
    }

    /**
     * The players received only what changed: here is how the table must be now.
     */
    private void checkTable() {
        String sum = TableText.sum(TableText.of(gameBoard));
        sendToAll(_ -> new TableCheck(gameBoard.getCurrentRound(), sum));
    }

    private void turnExpired() {
        send(gameBoard.getIndexCurrentPlayer(), new MoveTimeoutExpired());
        endTurn();
    }

    private void endTurn() {
        leaveMove();
        doneMoves.clear();
        try {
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
        if (gameBoard.isOver()) checkTable();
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

    /**
     * If another move is in progress it goes back first: the player has changed his mind.
     */
    @Override
    public void visit(ControllerMoveDrawAndPlaceDie event) {
        int index = event.getPlayerId();
        if (!isInTurn(event)) return;
        try {
            Dice chosen = event.isDieChosen() ? gameBoard.getDicePool().getDice(event.getDie()) : null;
            leaveMove();
            Player player = gameBoard.getPlayer(index);
            if (player.isHasPlaceANewDice()) throw new AlreadyPlaceANewDiceException();
            EffectGame place = placeDrafted();
            List<EffectGame> effects = player.isHasDrawNewDice() ? List.of(place)
                    : List.of(chosen == null ? new DrawDice() : new DrawDice(chosen), place);
            startMove(new Move(gameBoard, index, TurnOptions.NO_CARD, effects, false, options));
        } catch (GameException ex) {
            refuseMove(index, ex);
        }
    }

    @Override
    public void visit(ControllerMoveUseToolCard event) {
        int index = event.getPlayerId();
        if (!isInTurn(event) || isCardDecided(index)) return;
        leaveMove();
        if (gameBoard.getPlayer(index).isHasUsedToolCard()) {
            refuseMove(index, new AlreadyUseToolCardException());
            return;
        }
        sendOptions();
        send(index, new SelectToolCard());
    }

    /**
     * A die already drafted stays in hand if the card works on it.
     */
    @Override
    public void visit(ControllerSelectToolCard event) {
        int index = event.getPlayerId();
        if (!isInTurn(event) || isCardDecided(index)) return;
        int position = event.getIndexToolCard();
        try {
            ToolCard card = gameBoard.getToolCard(position);
            boolean solo = gameBoard.getRules().solo();
            // in the solo mode, if only the die in hand can pay the card, it goes back to the draft pool
            boolean keepsDie = move != null && move.getCard() == TurnOptions.NO_CARD && card.usesDraftedDie()
                    && (!solo || !gameBoard.diceThatPay(position).isEmpty());
            if (!keepsDie) leaveMove();
            TurnOptions before = keepsDie ? move.getOptions() : options;
            List<EffectGame> effects = new ArrayList<>(List.of(new UseToolCard(position)));
            if (solo) effects.add(new SpendDie(position));
            effects.addAll(card.createEffects(gameBoard.getPlayer(index)));
            Move next = new Move(gameBoard, index, position, effects, card.isRepeatable(), before);
            if (keepsDie) next.continueFrom(move);
            startMove(next);
        } catch (GameException ex) {
            refuseMove(index, ex);
        }
    }

    /**
     * A card that has rolled or drawn a die can't be left for another one: the die would stay in hand.
     */
    private boolean isCardDecided(int player) {
        if (move == null || move.getCard() == TurnOptions.NO_CARD || getBack() != TurnOptions.Back.NONE) return false;
        sendError(player, new AlreadyUseToolCardException(), false);
        continueMove(player);
        return true;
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
     * Goes back by one step, also in the moves already complete: until the end of the turn nothing is decided.
     */
    @Override
    public void visit(ControllerUndoDiceInsert event) {
        int index = event.getPlayerId();
        if (!isInTurn(event)) return;
        if (getBack() == TurnOptions.Back.NONE) {
            sendError(index, new GameException("Non c'è niente da annullare"), move == null);
            if (move != null) continueMove(index);
            return;
        }
        if (move == null) move = doneMoves.pop();
        try {
            if (move.stepBack()) {
                continueMove(index);
                return;
            }
        } catch (GameException ex) {
            throw new IllegalStateException(ex);
        }
        move = null;
        sendOptions();
        send(index, new MessageOk("Mossa annullata", true));
    }

    @Override
    public void visit(ControllerEnough event) {
        int index = event.getPlayerId();
        if (!isInTurn(event)) return;
        if (move == null || !move.isEnough()) {
            sendError(index, new GameException("La mossa non può finire qui"), move == null);
            if (move != null) continueMove(index);
            return;
        }
        leaveMove();
        endMove(index);
    }

    /**
     * @return a new effect each time, because it remembers where the die goes.
     */
    private static InsertDice placeDrafted() {
        return new InsertDice(true, true, true);
    }

    private void startMove(Move newMove) {
        move = newMove;
        continueMove(gameBoard.getIndexCurrentPlayer());
    }

    private void continueMove(int player) {
        try {
            EventClient request = move.advance();
            if (request == null) {
                doneMoves.push(move);
                move = null;
                endMove(player);
                return;
            }
            sendOptions();
            send(player, request);
        } catch (GameException ex) {
            refuseMove(player, ex);
        }
    }

    private void endMove(int player) {
        sendOptions();
        send(player, new MessageOk("Mossa conclusa", true));
    }

    /**
     * The move can't go on, the player has to choose another one.
     */
    private void refuseMove(int player, GameException ex) {
        leaveMove();
        sendOptions();
        sendError(player, ex, true);
    }

    /**
     * The player does something else.
     */
    private void leaveMove() {
        if (move == null) return;
        Move left = move;
        move = null;
        try {
            if (left.leave()) {
                doneMoves.push(left);
                options = findOptions(gameBoard.getIndexCurrentPlayer());
            } else {
                options = left.getOptions();
            }
        } catch (GameException ex) {
            throw new IllegalStateException(ex);
        }
    }

    // ---- what the player can do

    /**
     * Tells the current player what can be done. While a die is being placed the choices are the ones of before the
     * move, because the die can still go back.
     */
    private void sendOptions() {
        int player = gameBoard.getIndexCurrentPlayer();
        if (move == null) options = findOptions(player);
        send(player, move == null ? options : move.getOptions().during(move.getCard(), getBack(), move.isEnough()));
    }

    private TurnOptions.Back getBack() {
        Move last = move == null ? doneMoves.peek() : move;
        return last == null ? TurnOptions.Back.NONE : last.getBack();
    }

    private TurnOptions findOptions(int index) {
        Player player = gameBoard.getPlayer(index);
        DiceStack dice = new DiceStack();
        if (!player.isHasDrawNewDice()) {
            gameBoard.getDicePool().stream().filter(die -> placeDrafted().fits(player, die)).map(Dice::copy).forEach(dice::add);
        }
        String[] problems = IntStream.range(0, gameBoard.getToolCard().length)
                .mapToObj(card -> problemOf(index, card)).toArray(String[]::new);
        return new TurnOptions(dice, problems, TurnOptions.NO_CARD, getBack(), false);
    }

    private String problemOf(int player, int card) {
        try {
            gameBoard.checkToolCard(player, card);
            return "";
        } catch (AlreadyPlaceANewDiceException _) {
            return "Si usa prima di piazzare il dado" + (getBack() == TurnOptions.Back.DIE_TO_HAND ? ": riprendilo" : "");
        } catch (GameException ex) {
            return ex.getMessage();
        }
    }
}
