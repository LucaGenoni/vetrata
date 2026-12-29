package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.PlayerState;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * What the player sees of an opponent.
 */
class OpponentPanel extends VBox {

    private static final double WIDTH = 296;

    private final int index;
    private final Label name = Texts.label("", "name");
    private final VBox facts = new VBox(6);
    private final WindowView window = new WindowView(WindowView.SMALL).withoutHeader();

    OpponentPanel(int index) {
        super(4);
        this.index = index;
        getStyleClass().add("player");
        setMinWidth(WIDTH);
        setMaxWidth(WIDTH);
        getChildren().addAll(name, new HBox(8, window, facts));
    }

    void update(GameState state) {
        PlayerState player = state.getPlayers().get(index);
        name.setText(player.name());
        facts.getChildren().setAll(Texts.badge(Texts.count(player.tokens(), "segnalino", "segnalini"), "quiet"));
        if (!state.isOnline(index)) facts.getChildren().add(Texts.badge("Assente", "offline"));
        else if (state.isPlaying(index)) facts.getChildren().add(Texts.badge("Di turno", "turn"));
        for (Die die : player.hand()) facts.getChildren().add(new DieView(die, 26));
        window.update(player.window(), (_, _) -> false);
    }
}
