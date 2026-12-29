package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.CardState;
import it.polimi.se2018.view.gui.state.GameState;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * All the cards on the table that concern the player.
 */
class CardColumn extends VBox {

    static final double WIDTH = 350;

    private final VBox tools = new VBox(6);
    private final VBox objectives = new VBox(6);
    private final PlayerActions actions;
    private List<CardState> shownTools = List.of();
    private List<CardState> shownObjectives = List.of();

    CardColumn(PlayerActions actions) {
        super(6);
        this.actions = actions;
        setMinWidth(WIDTH);
        setMaxWidth(WIDTH);
        getChildren().addAll(Texts.label("Carte strumento", "heading"), tools,
                Texts.label("Obiettivi", "heading"), objectives);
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

    private void updateObjectives(GameState state) {
        if (state.getObjectives().equals(shownObjectives)) return;
        shownObjectives = state.getObjectives();
        objectives.getChildren().setAll(shownObjectives.stream().map(CardView::objective).toList());
    }
}
