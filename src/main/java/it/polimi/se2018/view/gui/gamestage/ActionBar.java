package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;

import java.util.stream.IntStream;

/**
 * The buttons of the player: the moves of the turn or, during a move, what is needed to finish it or cancel it.
 */
class ActionBar extends HBox {

    private static final int FACES = 6;

    private final Button place;
    private final Button tool;
    private final Button cancel;
    private final Button pass;
    private final HBox values;
    private final HBox steps;
    private final Button ranking;

    /**
     * @param showRanking what to do to go back to the final ranking.
     */
    ActionBar(PlayerActions actions, Runnable showRanking) {
        super(8);
        setAlignment(Pos.CENTER);
        place = Texts.button("Piazza un dado", actions::placeDie);
        tool = Texts.button("Usa una carta strumento", actions::useToolCard);
        cancel = Texts.button("Annulla", actions::cancelMove);
        ranking = Texts.button("Classifica", showRanking);
        pass = Texts.button("Passa il turno", actions::endTurn);
        values = new HBox(4);
        IntStream.rangeClosed(1, FACES).forEach(value ->
                values.getChildren().add(Texts.button(Integer.toString(value), () -> actions.answer(value))));
        steps = new HBox(4, Texts.button("Aumenta di 1", () -> actions.answer(1)),
                Texts.button("Diminuisci di 1", () -> actions.answer(-1)));
        values.getChildren().forEach(button -> button.getStyleClass().add("primary"));
        steps.getChildren().forEach(button -> button.getStyleClass().add("primary"));
        place.getStyleClass().add("primary");
        getChildren().addAll(place, tool, values, steps, cancel, pass, ranking);
    }

    void update(GameState state) {
        Request request = state.getRequest();
        boolean inProgress = request.isMoveInProgress();
        show(place, !inProgress && !state.isEnded());
        show(tool, !inProgress && !state.isEnded());
        show(cancel, inProgress);
        show(pass, !state.isEnded());
        show(ranking, state.getPodium() != null);
        show(values, request == Request.VALUE);
        show(steps, request == Request.STEP);
        place.setText(state.me().hand().isEmpty() ? "Piazza un dado" : "Piazza il dado in mano");
        place.setDisable(request != Request.MOVE);
        tool.setDisable(request != Request.MOVE);
        pass.setDisable(!state.isMyTurn());
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
