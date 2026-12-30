package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Pos;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;

/**
 * The dice that can be drawn in this round.
 */
class DraftPool extends VBox {

    private static final double CROWD_DIE = 44;
    private static final int CROWD_DICE_IN_A_ROW = 7;

    private final GridPane dice = new GridPane(8, 8);
    private final PlayerActions actions;

    DraftPool(PlayerActions actions) {
        super(6);
        this.actions = actions;
        setAlignment(Pos.CENTER);
        dice.setAlignment(Pos.CENTER);
        getChildren().addAll(Texts.label("Riserva", "heading"), dice);
    }

    void update(GameState state) {
        dice.getChildren().clear();
        // up to 13 dice: two rows, whose room is there also when they are fewer
        boolean crowd = Texts.isCrowd(state);
        double size = crowd ? CROWD_DIE : DieView.LARGE;
        dice.setMinHeight(crowd ? 2 * size + dice.getVgap() : size);
        for (Die die : state.getDraftPool()) {
            DieView view = new DieView(die, size);
            int index = dice.getChildren().size();
            boolean selectable = state.canTakeDie(die);
            Clickable.set(view, selectable, () -> actions.takeDie(index));
            Clickable.fade(view, !selectable && state.isMyTurn() && state.getRequest() != Request.NONE);
            dice.add(view, crowd ? index % CROWD_DICE_IN_A_ROW : index, crowd ? index / CROWD_DICE_IN_A_ROW : 0);
        }
    }
}
