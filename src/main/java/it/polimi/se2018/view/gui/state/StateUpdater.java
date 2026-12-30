package it.polimi.se2018.view.gui.state;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.ViewVisitor;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.EventClientFromController;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.ViewControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.GameProof;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.LuckRequest;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.game_state.TableCheck;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;

/**
 * Changes the {@link GameState} of a player with the events of the game. The events of the connection are left to who
 * has one.
 */
public class StateUpdater implements ViewVisitor, ViewControllerVisitor {

    protected GameState state = new GameState();

    public GameState getState() {
        return state;
    }

    @Override
    public void visit(EventClientFromController event) {
        event.acceptControllerEvent(this);
    }

    @Override
    public void visit(EventClientFromModel event) {
        event.acceptModelEvent(state);
    }

    @Override
    public void visit(AskLogin event) {
    }

    @Override
    public void visit(LoginResponse event) {
    }

    @Override
    public void visit(ConnectionDown event) {
    }

    @Override
    public void visit(Countdown event) {
        state.setCountdown(event.getSeconds());
    }

    @Override
    public void visit(GameBreak event) {
        state.setBreak(event.getOwner());
    }

    @Override
    public void visit(LuckRequest event) {
        // up to who can answer
    }

    @Override
    public void visit(TableCheck event) {
        state.check(event);
    }

    @Override
    public void visit(GameProof event) {
        // up to who remembers the game
    }

    @Override
    public void visit(StartGame event) {
        joinGame(event);
    }

    /**
     * The event says which player this one is.
     */
    protected void joinGame(EventClient event) {
        state.setMe(event.getPlayerId());
    }

    /**
     * The cards arrive with the updates of the model, so the screen that shows them opens by itself.
     */
    @Override
    public void visit(ShowAllCards event) {
        joinGame(event);
    }

    @Override
    public void visit(SelectInitialWindowPatternCard event) {
        joinGame(event);
        state.ask(Request.WINDOW);
    }

    @Override
    public void visit(InitialEnded event) {
        state.start();
    }

    @Override
    public void visit(MessageError event) {
        state.rejected(event.getMessage(), event.isShowMenuTurn());
    }

    @Override
    public void visit(MessageOk event) {
        state.accepted(event.getMessageConfirm(), event.isShowTurnMenu());
    }

    @Override
    public void visit(StartPlayerTurn event) {
        joinGame(event);
        state.startMyTurn();
        state.setTurnId(event.getTurn());
    }

    @Override
    public void visit(TurnOptions event) {
        state.setOptions(event);
    }

    @Override
    public void visit(WaitYourTurn event) {
        joinGame(event);
        state.waitFor(event.getIndexCurrentPlayer());
    }

    @Override
    public void visit(MoveTimeoutExpired event) {
        state.timeOver();
    }

    @Override
    public void visit(SelectDiceFromDraftPool event) {
        state.askDie(event.getAllowed() == null ? null : Die.listOf(event.getAllowed()));
    }

    @Override
    public void visit(SelectCellOfWindow event) {
        state.askCell(event.getCells(), event.getGains());
    }

    @Override
    public void visit(SelectToolCard event) {
        state.ask(Request.TOOL_CARD);
    }

    @Override
    public void visit(SelectDiceFromRoundTrack event) {
        state.ask(Request.TRACK_DIE);
    }

    @Override
    public void visit(SelectValueDice event) {
        state.ask(Request.VALUE);
    }

    @Override
    public void visit(SelectIncrementOrDecreaseDice event) {
        state.ask(Request.STEP);
    }

    @Override
    public void visit(EndGame event) {
        state.end();
    }
}
