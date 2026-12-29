package it.polimi.se2018.view.gui.gamestage;

import javafx.scene.Node;
import javafx.scene.input.KeyCode;

/**
 * Lets the player choose a node, with the mouse or with the keyboard.
 */
final class Clickable {

    private static final String STYLE = "selectable";
    private static final String OUT = "out";

    private Clickable() {
    }

    static void enable(Node node, Runnable action) {
        disable(node);
        node.getStyleClass().add(STYLE);
        listen(node, action);
    }

    /**
     * For what only shows something: it is not a move, so it has not the look of one.
     */
    static void listen(Node node, Runnable action) {
        node.setFocusTraversable(true);
        node.setOnMouseClicked(event -> action.run());
        node.setOnKeyPressed(event -> {
            if (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE) action.run();
        });
    }

    static void disable(Node node) {
        node.getStyleClass().remove(STYLE);
        node.setFocusTraversable(false);
        node.setOnMouseClicked(null);
        node.setOnKeyPressed(null);
    }

    /**
     * Fades what the player can't choose in the turn, so that the rest stands out.
     */
    static void fade(Node node, boolean out) {
        node.getStyleClass().remove(OUT);
        if (out) node.getStyleClass().add(OUT);
    }

    static void set(Node node, boolean enabled, Runnable action) {
        if (enabled) enable(node, action);
        else disable(node);
    }
}
