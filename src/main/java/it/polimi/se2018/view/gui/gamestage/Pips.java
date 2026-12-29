package it.polimi.se2018.view.gui.gamestage;

import javafx.scene.Group;
import javafx.scene.shape.Circle;

/**
 * The dots of a face of a die.
 */
final class Pips extends Group {

    /**
     * For each value, the dots as column and row in a grid of three by three.
     */
    private static final int[][][] FACES = {
            {{1, 1}},
            {{0, 0}, {2, 2}},
            {{0, 0}, {1, 1}, {2, 2}},
            {{0, 0}, {2, 0}, {0, 2}, {2, 2}},
            {{0, 0}, {2, 0}, {1, 1}, {0, 2}, {2, 2}},
            {{0, 0}, {2, 0}, {0, 1}, {2, 1}, {0, 2}, {2, 2}}
    };

    Pips(int value, double width, double height) {
        double radius = Math.min(width, height) * 0.1;
        for (int[] dot : FACES[value - 1]) {
            Circle circle = new Circle(width * (0.22 + 0.28 * dot[0]), height * (0.22 + 0.28 * dot[1]), radius);
            circle.getStyleClass().add("pip");
            getChildren().add(circle);
        }
        setManaged(false);
    }
}
