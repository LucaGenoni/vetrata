package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The dice left over in each round, and how many rounds are missing.
 */
class RoundTrack extends HBox {

    private static final double GAP = 3;
    private static final double DIE = 28;
    private static final int DICE_IN_A_ROW = 3;
    private static final double SLOT_WIDTH = 98;

    private final PlayerActions actions;
    private final Label round = Texts.label("", "strong");
    private final Label turn = Texts.label("", "muted");
    private final HBox slots = new HBox(4);

    RoundTrack(PlayerActions actions) {
        super(16);
        this.actions = actions;
        setAlignment(Pos.CENTER_LEFT);
        VBox progress = new VBox(round, turn);
        progress.setAlignment(Pos.CENTER_LEFT);
        progress.setMinWidth(110);
        HBox.setHgrow(slots, Priority.ALWAYS);
        getChildren().addAll(progress, slots);
    }

    void update(GameState state) {
        round.setText("Round " + state.getRound() + " di " + state.getNumberOfRounds());
        turn.setText("Turno " + state.getTurn() + " di " + state.getNumberOfTurns());
        slots.getChildren().clear();
        List<List<Die>> track = state.getRoundTrack();
        for (int i = 0; i < track.size(); i++) {
            VBox slot = slot(i, track.get(i), state.getRequest() == Request.TRACK_DIE);
            if (i + 1 == state.getRound() && !state.isEnded()) slot.getStyleClass().add("current");
            slots.getChildren().add(slot);
        }
    }

    private VBox slot(int index, List<Die> dice, boolean selectable) {
        GridPane pane = new GridPane(GAP, GAP);
        for (int i = 0; i < dice.size(); i++) {
            int indexInRound = i;
            DieView view = new DieView(dice.get(i), DIE);
            Clickable.set(view, selectable, () -> actions.answer(index, indexInRound));
            pane.add(view, i % DICE_IN_A_ROW, i / DICE_IN_A_ROW);
        }
        VBox slot = new VBox(2, Texts.label(Integer.toString(index + 1), "muted"), pane);
        slot.getStyleClass().add("slot");
        slot.setPrefWidth(SLOT_WIDTH);
        slot.setMinHeight(DIE + 26);
        HBox.setHgrow(slot, Priority.ALWAYS);
        return slot;
    }
}
