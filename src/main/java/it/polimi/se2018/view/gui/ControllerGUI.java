package it.polimi.se2018.view.gui;

import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.fair.GameWitness;
import it.polimi.se2018.fair.Verdict;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.LoginRequest;
import it.polimi.se2018.list_event.event_received_by_server.event_for_server.event_pre_game.StartRequest;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.AskLogin;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.ConnectionDown;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LoginResponse;
import it.polimi.se2018.network.discovery.ServerSearch;
import it.polimi.se2018.view.UIInterface;
import it.polimi.se2018.view.gui.gamestage.FinalRanking;
import it.polimi.se2018.view.gui.gamestage.GuiGame;
import it.polimi.se2018.view.gui.gamestage.Guide;
import it.polimi.se2018.view.gui.gamestage.WindowChoice;
import it.polimi.se2018.view.gui.stage.ConfirmBox;
import it.polimi.se2018.view.gui.stage.Invite;
import it.polimi.se2018.view.gui.stage.Login;
import it.polimi.se2018.view.gui.stage.SetUpConnection;
import it.polimi.se2018.view.gui.stage.WaitGame;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import it.polimi.se2018.view.gui.state.StateUpdater;
import javafx.animation.Animation;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Platform;
import javafx.geometry.Orientation;
import javafx.scene.Node;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.StackPane;
import javafx.util.Duration;

import java.util.function.Consumer;

/**
 * The link between the network and the scene: the events change the {@link GameState} and the scene is drawn again from
 * it, the choices of the player become events for the server. Everything here runs on the JavaFX thread.
 *
 * @author Luca Genoni
 */
public class ControllerGUI extends StateUpdater implements UIInterface, PlayerActions {

    private final StackPane root = new StackPane();
    private final ScrollPane scroll = new ScreenPane();
    private final ServerConnection.ClientMaker clientMaker;
    private final HostedServer hosted;
    private final Consumer<String> browser;
    private final SetUpConnection setUpConnection;
    private final Login login = new Login(this);
    private final WaitGame waitGame = new WaitGame(this);
    private final Timeline clock = new Timeline();

    private ServerConnection connection;
    private final GameWitness witness = new GameWitness(event -> connection.send(event), verdict -> Platform.runLater(() -> judge(verdict)));
    private Verdict verdict;
    private String nickname;
    private int idGame;
    private boolean hosting;
    private boolean inGame;
    private boolean lookingAtBoard;
    private WindowChoice windowChoice;
    private GuiGame board;

    /**
     * @param clientMaker how to reach the server.
     * @param search      how to find the servers of the local network.
     * @param hosted      server of who hosts a game from this window.
     * @param browser     opens an address in the browser.
     */
    ControllerGUI(ServerConnection.ClientMaker clientMaker, ServerSearch search, HostedServer hosted,
                  Consumer<String> browser) {
        setUpConnection = new SetUpConnection(this, search);
        this.clientMaker = clientMaker;
        this.hosted = hosted;
        this.browser = browser;
        scroll.setFitToWidth(true);
        scroll.setFitToHeight(true);
        root.getChildren().add(scroll);
        newGame("");
        show(setUpConnection);
        clock.getKeyFrames().add(new KeyFrame(Duration.millis(200), _ -> updateTime()));
        clock.setCycleCount(Animation.INDEFINITE);
        clock.play();
    }

    /**
     * The scroll bars are only for what can't be made smaller, so it asks for all the height of the screen it shows.
     */
    private static class ScreenPane extends ScrollPane {

        @Override
        public Orientation getContentBias() {
            return Orientation.HORIZONTAL;
        }

        @Override
        protected double computePrefHeight(double width) {
            return getContent() == null ? 0 : getContent().prefHeight(width);
        }
    }

    StackPane getRoot() {
        return root;
    }

    /**
     * Leaves the server before the program ends, and stops the one of this window.
     */
    void shutDown() {
        clock.stop();
        if (connection != null) connection.closeAndWait();
        hosted.close();
    }

    //------------------------------------------------------------------------------------------------------------------
    // NETWORK
    //------------------------------------------------------------------------------------------------------------------

    @Override
    public void showEventView(EventClient event) {
        Platform.runLater(() -> receive(event));
    }

    private void judge(Verdict found) {
        verdict = found;
        if (inGame) refresh();
    }

    private void receive(EventClient event) {
        event.acceptGeneric(this);
        witness.receive(event);
        if (inGame) refresh();
    }

    public void sendEventToNetwork(EventController event) {
        event.setPlayerId(state.getMe());
        event.setIdGame(idGame);
        witness.sent(event);
        connection.sendEventToNetwork(event);
    }

    /**
     * Sends a move. Until the reply arrives the player can't choose anything else, so a double click is harmless.
     */
    private void move(EventController event) {
        state.answered();
        sendEventToNetwork(event);
        refresh();
    }

    //------------------------------------------------------------------------------------------------------------------
    // SCREENS
    //------------------------------------------------------------------------------------------------------------------

    private void show(Node screen) {
        if (screen != waitGame) Invite.closeIn(root);
        if (scroll.getContent() != screen) scroll.setContent(screen);
    }

    /**
     * Draws the state of the game on the screen it belongs to.
     */
    private void refresh() {
        if (state.getPodium() != null && !lookingAtBoard) {
            show(new FinalRanking(state, verdict, this, () -> lookAtBoard(true)));
        } else if (state.isStarted() || state.isEnded()) {
            board.update(state);
            show(board);
        } else if (!state.getWindowChoices().isEmpty()) {
            windowChoice.update(state);
            show(windowChoice);
        } else {
            waitGame.update(nickname, state.getLobby());
            show(waitGame);
        }
    }

    private void updateTime() {
        board.updateTime(state);
        windowChoice.updateTime(state);
        waitGame.updateTime(state.getSecondsLeft());
    }

    @Override
    public void showGuide() {
        Guide.open(root);
    }

    private void lookAtBoard(boolean board) {
        lookingAtBoard = board;
        refresh();
    }

    private void backToStart(String error) {
        inGame = false;
        hosting = false;
        setUpConnection.open(error);
        show(setUpConnection);
    }

    //------------------------------------------------------------------------------------------------------------------
    // CHOICES OF THE PLAYER
    //------------------------------------------------------------------------------------------------------------------

    @Override
    public void connect(String ip, int port, int rmi0socket1) {
        if (hosted.canInviteFrom(ip, port, rmi0socket1)) {
            waitGame.showInvites(hosted.get().getPhoneUrl());
            prepareRemoteInvite();
        } else {
            waitGame.hideInvites();
        }
        connection = new ServerConnection(this::receive);
        connection.open(clientMaker, ip, port, rmi0socket1);
    }

    /**
     * The server starts in another thread. The player can give up in the meantime.
     */
    @Override
    public void hostGame() {
        hosting = true;
        Thread.ofVirtual().name("Hosted server").start(() -> {
            try {
                if (hosted.start()) Platform.runLater(this::enterHostedGame);
            } catch (ServerStartException ex) {
                Platform.runLater(() -> backToStart("Non è stato possibile avviare la partita: " + ex.getMessage() + "."));
            }
        });
    }

    private void enterHostedGame() {
        if (!hosting) return;
        hosting = false;
        connect(HostedServer.ADDRESS, hosted.get().getSocketPort(), HostedServer.SOCKET);
    }

    @Override
    public void prepareRemoteInvite() {
        hosted.inviteFromAnotherNetwork(state -> Platform.runLater(() -> waitGame.updateRemoteInvite(state)));
    }

    @Override
    public void inviteFromAnotherNetwork() {
        String url = "http://localhost:" + hosted.get().getWebPort() + "/#bridge";
        browser.accept(url);
        Invite.fromAnotherNetwork(root, url);
    }

    /**
     * The state starts from here, because the events of the game may come before the reply to the login.
     */
    @Override
    public void login(String chosenName) {
        newGame(chosenName);
        connection.send(new LoginRequest(chosenName));
    }

    @Override
    public void startNow() {
        connection.send(new StartRequest());
    }

    private void newGame(String chosenName) {
        nickname = chosenName;
        idGame = 0;
        verdict = null;
        state = new GameState();
        lookingAtBoard = false;
        windowChoice = new WindowChoice(this);
        board = new GuiGame(this, () -> lookAtBoard(false));
    }

    @Override
    public void disconnect() {
        if (connection != null) connection.close();
        backToStart("");
    }

    @Override
    public void leaveGame() {
        ifSure("Vuoi uscire dalla partita?", "Lascia la partita", this::disconnect);
    }

    /**
     * Runs the action that closes the window, after a confirmation if someone would lose a game.
     */
    void closeWindow(Runnable close) {
        if (hosted.hasPlayers()) {
            ConfirmBox.ask(root, "Se chiudi il gioco, la partita che ospiti finisce per tutti.", "Chiudi il gioco", close);
        } else {
            ifSure("Vuoi uscire dal gioco?", "Chiudi il gioco", close);
        }
    }

    private void ifSure(String question, String confirm, Runnable action) {
        if (inGame && !state.isEnded()) ConfirmBox.ask(root, question, confirm, action);
        else action.run();
    }

    @Override
    public void chooseWindow(int index) {
        ControllerSelectInitialWindowPatternCard event = new ControllerSelectInitialWindowPatternCard();
        event.setSelectedIndex(index);
        move(event);
    }

    @Override
    public void takeDie(int index) {
        if (state.getRequest() == Request.DRAFT_DIE) answer(index);
        else move(new ControllerMoveDrawAndPlaceDie(index));
    }

    @Override
    public void selectToolCard(int index) {
        ControllerSelectToolCard event = new ControllerSelectToolCard();
        event.setIndexToolCard(index);
        move(event);
    }

    @Override
    public void answer(int... info) {
        ControllerInfoEffect event = new ControllerInfoEffect();
        event.setInfo(info);
        move(event);
    }

    /**
     * Does nothing if there is no move to stop, because the key works at any moment.
     */
    @Override
    public void cancelMove() {
        boolean covered = root.getChildren().size() > 1;
        if (inGame && !covered && !state.getBackText().isEmpty()) move(new ControllerUndoDiceInsert());
    }

    @Override
    public void stopCard() {
        move(new ControllerEnough());
    }

    @Override
    public void changeBreak(boolean start) {
        sendEventToNetwork(new ControllerBreak(start));
    }

    @Override
    public void endTurn() {
        move(new ControllerEndTurn());
    }

    //------------------------------------------------------------------------------------------------------------------
    // EVENTS OF THE SERVER
    //------------------------------------------------------------------------------------------------------------------

    @Override
    public void visit(AskLogin event) {
        login.open("");
        show(login);
    }

    @Override
    public void visit(LoginResponse event) {
        if (event.isLoginSuccessFull()) {
            if (event.getNickname() != null) nickname = event.getNickname();
            inGame = true;
        } else {
            login.open(event.getCause());
            show(login);
        }
    }

    /**
     * After the end of the game the ranking stays on the screen.
     */
    @Override
    public void visit(ConnectionDown event) {
        connection.close();
        if (inGame && state.isEnded()) return;
        String cause = event.isDisconnectionWasRequested() ? "" : event.getCause();
        if (inGame && !cause.isEmpty()) {
            cause += "\nPer rientrare in partita collegati di nuovo con lo stesso nome: " + nickname + ".";
        }
        backToStart(cause);
    }

    @Override
    protected void joinGame(EventClient event) {
        super.joinGame(event);
        inGame = true;
        idGame = event.getIdGame();
    }
}
