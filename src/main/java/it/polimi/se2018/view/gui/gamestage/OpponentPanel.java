package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.PlayerState;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

/**
 * What the player sees of an opponent.
 */
class OpponentPanel extends VBox {

    private static final double HAND = 44;
    private static final double WIDTH = 276;

    private final int index;
    private final Label name = Texts.label("", "name");
    private final Label standing = Texts.label("", "standing");
    private final VBox facts = new VBox(6);
    private final WindowView window = new WindowView(WindowView.SMALL).withoutHeader();

    OpponentPanel(int index) {
        super(4);
        this.index = index;
        getStyleClass().add("player");
        setMinWidth(WIDTH);
        setMaxWidth(WIDTH);
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        standing.setMinWidth(USE_PREF_SIZE);
        getChildren().addAll(new HBox(8, name, standing), new HBox(8, window, facts));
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
        if (!player.hand().isEmpty()) facts.getChildren().add(Texts.label("In mano", "in-hand"));
        for (Die die : player.hand()) facts.getChildren().add(new DieView(die, HAND));
        window.update(player.window(), (_, _) -> false);
    }
}
