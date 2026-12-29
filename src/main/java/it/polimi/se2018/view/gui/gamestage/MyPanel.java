package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.PlayerState;
import it.polimi.se2018.view.gui.state.Points;
import it.polimi.se2018.view.gui.state.Request;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

/**
 * The window of the player, with the dice he holds and his tokens.
 */
class MyPanel extends HBox {

    private static final String SCHEME = "Vedi lo schema";
    private static final String DICE = "Vedi i dadi";

    private final Label name = Texts.label("", "name");
    private final Label tokens = Texts.label("");
    private final Label total = Texts.label("", "total");
    private final Label objectives = Texts.label("");
    private final Label emptyCells = Texts.label("");
    private final VBox points = new VBox(2);
    private final HBox hand = new HBox(6);
    private final WindowView window;
    private final Label standing = Texts.label("");
    private Runnable onScheme = () -> {
    };
    private final Button scheme = Texts.button(SCHEME, () -> onScheme.run());

    MyPanel(PlayerActions actions) {
        super(20);
        setAlignment(Pos.CENTER);
        getStyleClass().add("mine");
        window = new WindowView(WindowView.LARGE, actions::answer);
        scheme.getStyleClass().add("small");
        window.addButton(scheme);
        hand.setMinHeight(DieView.LARGE);
        points.getChildren().addAll(Texts.label("Punti in questo momento", "heading"), total, objectives, tokens, emptyCells, standing);
        VBox facts = new VBox(6, name, points, Texts.label("Dado in mano", "heading"), hand);
        facts.setPrefWidth(200);
        facts.setMinWidth(160);
        getChildren().addAll(window, facts);
    }

    void setOnLook(WindowView.CellAction look, Runnable leave) {
        window.setOnLook(look, leave);
    }

    /**
     * @param change what to do when the player wants to see the window without the dice, or with them again.
     */
    void setOnScheme(Runnable change) {
        onScheme = change;
    }

    void setScheme(boolean shown) {
        window.setScheme(shown);
        scheme.setText(shown ? DICE : SCHEME);
    }

    void update(GameState state) {
        PlayerState me = state.me();
        name.setText(me.name());
        updatePoints(state.getPoints());
        standing.setText("Senza segreto: " + Texts.standing(state, state.getMe()));
        if (me.hand().isEmpty()) hand.getChildren().setAll(Texts.label("Nessuno", "muted"));
        else hand.getChildren().setAll(me.hand().stream().map(die -> new DieView(die, DieView.LARGE)).toList());
        window.update(me.window(), state::canChooseCell, state.getRequest() == Request.CELL);
        window.showGains(state);
    }

    /**
     * @param objective index of the objective that the player looks at, or -1.
     */
    void showSources(GameState state, int objective) {
        window.showSources(state, state.getMe(), objective);
    }

    private void updatePoints(Points now) {
        points.setVisible(now != null);
        if (now == null) return;
        total.setText(Texts.signed(now.total()).replace("+", ""));
        objectives.setText(Texts.signed(now.ofObjectives()) + " dagli obiettivi");
        tokens.setText(Texts.signed(now.tokens()) + " dai segnalini");
        emptyCells.setText(Texts.signed(-now.emptyCells()) + " dalle caselle vuote");
    }
}
