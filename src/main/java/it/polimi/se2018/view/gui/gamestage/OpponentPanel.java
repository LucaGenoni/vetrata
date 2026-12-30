package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.PlayerState;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * What the player sees of an opponent.
 */
class OpponentPanel extends VBox {

    private static final double HAND = 44;
    private static final double WIDTH = 276;
    private static final double COMPACT_WIDTH = 138;
    private static final double COMPACT_CELL = 20;
    private static final double COMPACT_HAND = 22;

    private final int index;
    private final Label name = Texts.label("", "name");
    private final Label standing = Texts.label("", "standing");
    private final Pane facts;
    private final WindowView window;
    private final double handSize;

    /**
     * @param compact true to take little room: the facts go under the window.
     */
    OpponentPanel(int index, boolean compact) {
        super(4);
        this.index = index;
        facts = compact ? new FlowPane(4, 2) : new VBox(6);
        window = new WindowView(compact ? COMPACT_CELL : WindowView.SMALL).withoutHeader();
        handSize = compact ? COMPACT_HAND : HAND;
        getStyleClass().add("player");
        if (compact) getStyleClass().add("compact");
        double width = compact ? COMPACT_WIDTH : WIDTH;
        setMinWidth(width);
        setMaxWidth(width);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        standing.setMinWidth(USE_PREF_SIZE);
        if (compact) {
            ((FlowPane) facts).setPrefWrapLength(COMPACT_WIDTH - 16);
            facts.setMinHeight(COMPACT_HAND);
            getChildren().addAll(name, standing, window, facts);
        } else {
            getChildren().addAll(new HBox(8, name, standing), new HBox(8, window, facts));
        }
    }

    /**
     * @param objective index of the objective that the player looks at, or -1.
     */
    void showSources(GameState state, int objective) {
        window.showSources(state, index, objective);
    }

    void update(GameState state) {
        PlayerState player = state.getPlayers().get(index);
        name.setText(player.name());
        standing.setText(Texts.standing(state, index));
        facts.getChildren().setAll(Texts.badge(Texts.count(player.tokens(), "segnalino", "segnalini"), "quiet"));
        if (!state.isOnline(index)) facts.getChildren().add(Texts.badge("Assente", "offline"));
        else if (state.isPlaying(index)) facts.getChildren().add(Texts.badge("Di turno", "turn"));
        if (!player.hand().isEmpty()) {
            // together, so the die never goes on a line without its words
            HBox hand = new HBox(4, Texts.label("In mano", "in-hand"));
            for (Die die : player.hand()) hand.getChildren().add(new DieView(die, handSize));
            if (facts instanceof VBox) facts.getChildren().addAll(List.copyOf(hand.getChildren()));
            else facts.getChildren().add(hand);
        }
        window.update(player.window(), (_, _) -> false);
    }
}
