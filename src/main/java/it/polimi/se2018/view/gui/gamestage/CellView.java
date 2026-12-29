package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.CellState;
import it.polimi.se2018.view.gui.state.Points;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;

/**
 * A cell of a window: its die or, if it is empty, its restriction.
 */
class CellView extends StackPane {

    private static final double MARGIN = 6;

    private final double size;
    private final Label gain = Texts.badge("", "gain");
    private CellState shown;

    CellView(double size) {
        this.size = size;
        getStyleClass().add("cell");
        StackPane.setAlignment(gain, Pos.BOTTOM_RIGHT);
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

    /**
     * @param points what the die in hand gives here, shown in a corner.
     */
    void showGain(Points points) {
        getChildren().remove(gain);
        if (points == null) return;
        gain.setText(Texts.signed(points.total()));
        getChildren().add(gain);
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
