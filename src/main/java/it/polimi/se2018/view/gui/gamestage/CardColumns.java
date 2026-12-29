package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.CardState;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Points;
import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.function.IntConsumer;

/**
 * All the cards on the table that concern the player: what can be used on the left, what gives points on the right.
 */
class CardColumns extends HBox {

    private static final double WIDTH = 284;

    private final VBox tools = new VBox(6);
    private final VBox objectives = new VBox(6);
    private final PlayerActions actions;
    private List<CardState> shownTools = List.of();
    private List<CardState> shownObjectives = List.of();

    CardColumns(PlayerActions actions) {
        super(12);
        this.actions = actions;
        getChildren().addAll(column("Carte strumento", tools), column("Obiettivi", objectives));
    }

    private static VBox column(String title, VBox cards) {
        VBox column = new VBox(6, Texts.label(title, "heading"), cards);
        column.setMinWidth(WIDTH);
        column.setMaxWidth(WIDTH);
        return column;
    }

    void update(GameState state) {
        updateTools(state);
        updateObjectives(state);
    }

    private void updateTools(GameState state) {
        if (!state.getToolCards().equals(shownTools)) {
            shownTools = state.getToolCards();
            tools.getChildren().setAll(shownTools.stream().map(CardView::toolCard).toList());
        }
        for (int i = 0; i < tools.getChildren().size(); i++) {
            int index = i;
            CardView view = (CardView) tools.getChildren().get(i);
            Clickable.set(view, state.canUseCard(i), () -> actions.selectToolCard(index));
            if (state.isCardInUse(i)) view.setStatus("La stai usando", "in-use");
            else if (state.canUseCard(i)) view.setStatus("Puoi usarla", "usable");
            else view.setStatus(state.getCardProblem(i), "unusable");
        }
    }

    /**
     * @param gain how a die would change the points, or null.
     */
    void showGain(Points gain) {
        for (int i = 0; i < objectives.getChildren().size(); i++) {
            ((CardView) objectives.getChildren().get(i)).showGain(gain == null || i >= gain.objectives().size() ? 0 : gain.objectives().get(i));
        }
    }

    /**
     * @param look what to do when the player chooses an objective, by its index.
     */
    void setOnObjective(IntConsumer look) {
        for (int i = 0; i < objectives.getChildren().size(); i++) {
            int index = i;
            Node view = objectives.getChildren().get(i);
            view.setCursor(Cursor.HAND);
            Clickable.listen(view, () -> look.accept(index));
        }
    }

    /**
     * @param chosen index of the objective whose dice are pointed out, or -1.
     */
    void showChosen(int chosen) {
        for (int i = 0; i < objectives.getChildren().size(); i++) {
            ((CardView) objectives.getChildren().get(i)).setLookedAt(i == chosen);
        }
    }

    private void updateObjectives(GameState state) {
        if (!state.getObjectives().equals(shownObjectives)) {
            shownObjectives = state.getObjectives();
            objectives.getChildren().setAll(shownObjectives.stream().map(CardView::objective).toList());
        }
        if (state.getPoints() == null) return;
        List<Integer> points = state.getPoints().objectives();
        for (int i = 0; i < Math.min(points.size(), shownObjectives.size()); i++) {
            ((CardView) objectives.getChildren().get(i)).showPoints(points.get(i));
        }
    }
}
