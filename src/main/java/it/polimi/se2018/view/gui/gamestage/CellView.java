package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.CellState;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

/**
 * A cell of a window: its die or, if it is empty, its restriction.
 */
class CellView extends StackPane {

    private static final double MARGIN = 6;

    private final double size;
    private CellState shown;

    CellView(double size) {
        this.size = size;
        getStyleClass().add("cell");
        setMinSize(size, size);
        setMaxSize(size, size);
    }

    void update(CellState cell) {
        if (cell.equals(shown)) return;
        shown = cell;
        getStyleClass().setAll("cell");
        getChildren().clear();
        if (cell.color() != null) getStyleClass().add(Texts.colorStyle(cell.color()));
        if (cell.value() != 0) getStyleClass().add("value");
        if (cell.die() != null) getChildren().add(new DieView(cell.die(), size - MARGIN));
        else showRestriction(cell);
    }

    private void showRestriction(CellState cell) {
        if (cell.color() != null) {
            Label sign = new Label(Texts.colorSign(cell.color()));
            sign.getStyleClass().add("sign");
            sign.setStyle("-fx-font-size: " + size * 0.32 + "px");
            getChildren().add(sign);
        } else if (cell.value() != 0) {
            getChildren().add(new Pips(cell.value(), size, size));
        }
    }
}
