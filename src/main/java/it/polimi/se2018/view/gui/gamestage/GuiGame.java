package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Points;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The game board: it puts the components together and draws in them the state of the game.
 *
 * @author Luca Genoni
 */
public class GuiGame extends BorderPane {

    private static final double GAP = 12;
    private static final int NONE = -1;

    private final RoundTrack roundTrack;
    private final StatusBar status;
    private final MyPanel me;
    private final DraftPool draftPool;
    private final ActionBar actionBar;
    private final CardColumns cards;
    private final GridPane opponents = new GridPane(8, 8);
    private int objective = NONE;
    private boolean scheme;
    private Request request;

    /**
     * @param showRanking what to do to go back to the final ranking.
     */
    public GuiGame(PlayerActions actions, Runnable showRanking) {
        getStyleClass().add("screen");
        roundTrack = new RoundTrack(actions);
        status = new StatusBar(actions);
        me = new MyPanel(actions);
        draftPool = new DraftPool(actions);
        actionBar = new ActionBar(actions, showRanking);
        cards = new CardColumns(actions);

        Button guide = Texts.button("Guida", actions::showGuide);
        Button leave = Texts.button("Esci", actions::leaveGame);
        VBox buttons = new VBox(4, guide, leave);
        buttons.getStyleClass().add("small-buttons");
        guide.setMaxWidth(Double.MAX_VALUE);
        leave.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(roundTrack, Priority.ALWAYS);
        HBox top = new HBox(GAP, roundTrack, buttons);
        top.setAlignment(Pos.CENTER_LEFT);

        VBox center = new VBox(GAP, status, me, draftPool, actionBar);
        center.setAlignment(Pos.TOP_CENTER);
        center.setPadding(new Insets(0, GAP, 0, GAP));

        setTop(top);
        BorderPane.setMargin(top, new Insets(0, 0, GAP, 0));
        setLeft(opponents);
        setCenter(center);
        setRight(cards);
    }

    public void update(GameState state) {
        if (state.getRequest() != request) {
            objective = NONE;
            scheme = false;
        }
        request = state.getRequest();
        roundTrack.update(state);
        status.update(state);
        me.setScheme(scheme);
        me.setOnScheme(() -> changeScheme(state));
        me.update(state);
        draftPool.update(state);
        actionBar.update(state);
        cards.update(state);
        cards.setOnObjective(index -> lookAt(state, index));
        cards.showChosen(objective);
        showSources(state);
        explain(state, state.getBestGain());
        me.setOnLook((row, column) -> {
            if (state.canChooseCell(row, column)) explain(state, state.getGain(row, column));
        }, () -> explain(state, state.getBestGain()));
        for (Node part : List.of(me, draftPool, cards, opponents, roundTrack)) Clickable.fade(part, state.isOnBreak());
    }

    /**
     * Points out in the window the dice that give the points of an objective, until it is chosen again.
     */
    private void lookAt(GameState state, int index) {
        objective = objective == index ? NONE : index;
        scheme = false;
        redrawWindow(state);
    }

    /**
     * Hides the dice of the window for a moment, to read the restrictions under them.
     */
    private void changeScheme(GameState state) {
        scheme = !scheme;
        objective = NONE;
        redrawWindow(state);
    }

    private void redrawWindow(GameState state) {
        me.setScheme(scheme);
        me.update(state);
        showSources(state);
        cards.showChosen(objective);
    }

    /**
     * Shows where the points of the die in hand come from: of the best cell, until the player points at another one.
     */
    private void explain(GameState state, Points gain) {
        cards.showGain(gain);
        if (gain != null) status.explain(state.explain(gain));
    }

    public void updateTime(GameState state) {
        status.updateTime(state);
    }

    /**
     * Everybody's points of the public objectives can be counted on the table, the private one shows only its owner's.
     */
    private void showSources(GameState state) {
        updateOpponents(state);
        me.showSources(state, objective);
        opponents.getChildren().forEach(panel -> ((OpponentPanel) panel).showSources(state, objective));
    }

    private void updateOpponents(GameState state) {
        if (opponents.getChildren().size() != state.getPlayers().size() - 1) buildOpponents(state);
        opponents.getChildren().forEach(panel -> ((OpponentPanel) panel).update(state));
    }

    private void buildOpponents(GameState state) {
        opponents.getChildren().clear();
        boolean crowd = Texts.isCrowd(state);
        for (int i = 0; i < state.getPlayers().size(); i++) {
            if (i == state.getMe()) continue;
            int place = opponents.getChildren().size();
            // five opponents do not fit one above the other
            opponents.add(new OpponentPanel(i, crowd), crowd ? place % 2 : 0, crowd ? place / 2 : place);
        }
    }
}
