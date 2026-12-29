package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.Die;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;

/**
 * A die: a colored square with its dots and, below, the sign of the color for who can't tell the colors apart.
 */
class DieView extends Pane {

    static final double LARGE = 50;

    private static final double CORNER = 0.2;

    private final Die die;

    DieView(Die die, double size) {
        this.die = die;
        double bandHeight = Math.max(12, size * 0.26);
        double faceHeight = size - bandHeight;
        getStyleClass().addAll("die", Texts.colorStyle(die.color()), "v" + die.value());
        setMinSize(size, size);
        setMaxSize(size, size);

        Rectangle face = new Rectangle(size, size);
        face.setArcWidth(size * CORNER * 2);
        face.setArcHeight(size * CORNER * 2);
        face.getStyleClass().add("face");

        Label sign = new Label(Texts.colorSign(die.color()));
        sign.getStyleClass().add("sign");
        sign.setStyle("-fx-font-size: " + bandHeight * 0.75 + "px");
        sign.setAlignment(Pos.CENTER);
        sign.resizeRelocate(0, faceHeight - bandHeight * 0.12, size, bandHeight);
        sign.setManaged(false);

        getChildren().addAll(face, new Pips(die.value(), size, faceHeight), sign);
        setAccessibleText(Texts.colorName(die.color()) + " " + die.value());
    }

    Die getDie() {
        return die;
    }
}
