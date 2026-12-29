package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * A screen before the game: a title, some fields and a line for what went wrong.
 */
abstract class Form extends StackPane {

    static final double WIDTH = 420;

    private final Label message = Texts.label("", "notice");
    private final VBox box = new VBox(14);

    Form(String title) {
        getStyleClass().add("screen");
        box.getStyleClass().add("form");
        box.setMaxSize(WIDTH, Region.USE_PREF_SIZE);
        box.setAlignment(Pos.TOP_LEFT);
        box.getChildren().addAll(Texts.label(title, "title"), message);
        showMessage("", false);
        getChildren().add(box);
    }

    final void setBoxWidth(double width) {
        box.setMaxWidth(width);
    }

    final void addAll(Node... nodes) {
        box.getChildren().addAll(nodes);
    }

    static VBox field(String name, Node input) {
        Label label = Texts.label(name, "strong");
        label.setLabelFor(input);
        return new VBox(4, label, input);
    }

    final void showMessage(String text, boolean error) {
        message.setText(text);
        message.setVisible(!text.isEmpty());
        message.setManaged(!text.isEmpty());
        message.getStyleClass().setAll("label", "notice", error ? "error" : "info");
    }
}
