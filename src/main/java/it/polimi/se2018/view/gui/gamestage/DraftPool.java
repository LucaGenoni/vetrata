package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Pos;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The dice that can be drawn in this round.
 */
class DraftPool extends VBox {

    private final HBox dice = new HBox(8);
    private final PlayerActions actions;

    DraftPool(PlayerActions actions) {
        super(6);
        this.actions = actions;
        setAlignment(Pos.CENTER);
        dice.setAlignment(Pos.CENTER);
        dice.setMinHeight(DieView.LARGE);
        getChildren().addAll(Texts.label("Riserva", "heading"), dice);
    }

    void update(GameState state) {
        dice.getChildren().clear();
        for (Die die : state.getDraftPool()) {
            DieView view = new DieView(die, DieView.LARGE);
            int index = dice.getChildren().size();
            Clickable.set(view, state.getRequest() == Request.DRAFT_DIE, () -> actions.answer(index));
            dice.getChildren().add(view);
        }
    }
}
