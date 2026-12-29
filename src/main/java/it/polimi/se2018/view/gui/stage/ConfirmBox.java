package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * A question laid over the scene. It never blocks the thread of the scene, so the game goes on behind it.
 *
 * @author Luca Genoni
 */
public class ConfirmBox extends StackPane {

    private final Pane root;

    /**
     * @param root    pane that holds the scene.
     * @param confirm text of the button that runs the action.
     */
    private ConfirmBox(Pane root, String question, String confirm, Runnable action) {
        this.root = root;
        getStyleClass().add("veil");
        Button yes = Texts.button(confirm, () -> {
            close();
            action.run();
        });
        yes.getStyleClass().add("primary");
        Button no = Texts.button("Rimani", this::close);
        no.setCancelButton(true);
        HBox buttons = new HBox(8, yes, no);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        VBox box = new VBox(20, Texts.label(question, "prompt"), buttons);
        box.getStyleClass().add("form");
        box.setMaxSize(400, Region.USE_PREF_SIZE);
        getChildren().add(box);
    }

    /**
     * Asks the question, unless another one is already waiting for an answer.
     */
    public static void ask(Pane root, String question, String confirm, Runnable action) {
        if (root.getChildren().getLast() instanceof ConfirmBox) return;
        root.getChildren().add(new ConfirmBox(root, question, confirm, action));
    }

    private void close() {
        root.getChildren().remove(this);
    }
}
