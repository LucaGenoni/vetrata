package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * The game board: it puts the components together and draws in them the state of the game.
 *
 * @author Luca Genoni
 */
public class GuiGame extends BorderPane {

    private static final double GAP = 12;

    private final RoundTrack roundTrack;
    private final StatusBar status = new StatusBar();
    private final MyPanel me;
    private final DraftPool draftPool;
    private final ActionBar actionBar;
    private final CardColumn cards;
    private final VBox opponents = new VBox(8);

    /**
     * @param showRanking what to do to go back to the final ranking.
     */
    public GuiGame(PlayerActions actions, Runnable showRanking) {
        getStyleClass().add("screen");
        roundTrack = new RoundTrack(actions);
        me = new MyPanel(actions);
        draftPool = new DraftPool(actions);
        actionBar = new ActionBar(actions, showRanking);
        cards = new CardColumn(actions);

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
        roundTrack.update(state);
        status.update(state);
        me.update(state);
        draftPool.update(state);
        actionBar.update(state);
        cards.update(state);
        updateOpponents(state);
    }

    public void updateTime(GameState state) {
        status.updateTime(state);
    }

    private void updateOpponents(GameState state) {
        if (opponents.getChildren().size() != state.getPlayers().size() - 1) buildOpponents(state);
        opponents.getChildren().forEach(panel -> ((OpponentPanel) panel).update(state));
    }

    private void buildOpponents(GameState state) {
        opponents.getChildren().clear();
        for (int i = 0; i < state.getPlayers().size(); i++) {
            if (i != state.getMe()) opponents.getChildren().add(new OpponentPanel(i));
        }
    }
}
