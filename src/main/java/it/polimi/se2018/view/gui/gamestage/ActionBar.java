package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.stream.IntStream;

/**
 * The buttons of the player: what a move needs, how to stop it and the end of the turn. The moves start
 * from the dice and from the cards.
 */
class ActionBar extends VBox {

    private static final int FACES = 6;
    private static final double CANCEL_WIDTH = 150;

    private final Button cancel;
    private final Button enough;
    private final Button pass;
    private final HBox values;
    private final HBox steps;
    private final Button increase;
    private final Button decrease;
    private final Button ranking;

    /**
     * @param showRanking what to do to go back to the final ranking.
     */
    ActionBar(PlayerActions actions, Runnable showRanking) {
        super(8);
        setAlignment(Pos.CENTER);
        cancel = Texts.button("", actions::cancelMove);
        cancel.getStyleClass().add("back");
        cancel.setMinWidth(CANCEL_WIDTH);
        enough = Texts.button("Basta così", actions::stopCard);
        enough.getStyleClass().add("primary");
        ranking = Texts.button("Classifica", showRanking);
        pass = Texts.button("Passa il turno", actions::endTurn);
        values = new HBox(4);
        IntStream.rangeClosed(1, FACES).forEach(value ->
                values.getChildren().add(Texts.button(Integer.toString(value), () -> actions.answer(value))));
        increase = Texts.button("Aumenta di 1", () -> actions.answer(1));
        decrease = Texts.button("Diminuisci di 1", () -> actions.answer(-1));
        steps = new HBox(4, increase, decrease);
        values.getChildren().forEach(button -> button.getStyleClass().add("primary"));
        steps.getChildren().forEach(button -> button.getStyleClass().add("primary"));
        values.setAlignment(Pos.CENTER);
        steps.setAlignment(Pos.CENTER);
        HBox buttons = new HBox(8, cancel, enough, pass, ranking);
        buttons.setAlignment(Pos.CENTER);
        getChildren().addAll(values, steps, buttons);
    }

    void update(GameState state) {
        Request request = state.getRequest();
        cancel.setText(state.getBackText());
        cancel.setVisible(!state.getBackText().isEmpty()); //its place stays, so the others do not move
        show(enough, state.isEnough());
        show(pass, !state.isEnded());
        show(ranking, state.getPodium() != null);
        show(values, request == Request.VALUE);
        show(steps, request == Request.STEP);
        int value = state.me().hand().isEmpty() ? 0 : state.me().hand().getFirst().value();
        increase.setDisable(value == FACES);
        decrease.setDisable(value == 1);
        pass.setDisable(!state.isMyTurn() || state.isOnBreak());
        pass.getStyleClass().remove("primary");
        if (state.hasOnlyToPass()) pass.getStyleClass().add("primary");
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
