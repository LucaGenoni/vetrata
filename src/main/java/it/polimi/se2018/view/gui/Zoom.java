package it.polimi.se2018.view.gui;

import javafx.scene.layout.Region;
import javafx.scene.transform.Scale;

/**
 * Makes its content as large as the window allows. The content always has at least the room it was designed for, and
 * what is taller than that is drawn smaller: nothing ends out of the window.
 */
class Zoom extends Region {

    static final double WIDTH = 1440;
    static final double HEIGHT = 720;

    private static final double SMALLEST = 0.5;
    private static final double STEP = 0.98;

    private final Region content;
    private final Scale scale = new Scale();

    Zoom(Region content) {
        this.content = content;
        content.getTransforms().add(scale);
        getChildren().add(content);
    }

    double getZoom() {
        return scale.getX();
    }

    @Override
    protected void layoutChildren() {
        double zoom = Math.min(getWidth() / WIDTH, getHeight() / HEIGHT);
        if (zoom <= 0) return;
        while (zoom > SMALLEST && content.prefHeight(getWidth() / zoom) > getHeight() / zoom) zoom *= STEP;
        scale.setX(zoom);
        scale.setY(zoom);
        content.resizeRelocate(0, 0, getWidth() / zoom, getHeight() / zoom);
    }
}
