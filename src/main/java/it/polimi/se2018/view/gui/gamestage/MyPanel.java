package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.PlayerState;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The window of the player, with the dice he holds and his tokens.
 */
class MyPanel extends HBox {

    private final Label name = Texts.label("", "name");
    private final Label tokens = Texts.label("");
    private final Label points = Texts.label("");
    private final HBox hand = new HBox(6);
    private final WindowView window;

    MyPanel(PlayerActions actions) {
        super(20);
        setAlignment(Pos.CENTER);
        window = new WindowView(WindowView.LARGE, actions::answer);
        hand.setMinHeight(DieView.LARGE);
        VBox facts = new VBox(8, name, tokens, points, Texts.label("Dado in mano", "heading"), hand);
        facts.setPrefWidth(200);
        facts.setMinWidth(160);
        getChildren().addAll(window, facts);
    }

    void update(GameState state) {
        PlayerState me = state.me();
        name.setText(me.name());
        tokens.setText(Texts.count(me.tokens(), "segnalino favore", "segnalini favore"));
        points.setVisible(state.getPoints().isPresent());
        points.setText("Punti provvisori: " + state.getPoints().orElse(0));
        if (me.hand().isEmpty()) hand.getChildren().setAll(Texts.label("Nessuno", "muted"));
        else hand.getChildren().setAll(me.hand().stream().map(die -> new DieView(die, DieView.LARGE)).toList());
        window.update(me.window(), state::canChooseCell, state.getRequest() == Request.CELL);
    }
}
