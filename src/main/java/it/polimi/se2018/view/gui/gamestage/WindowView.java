package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.view.gui.state.CellState;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.WindowState;
import javafx.beans.value.ChangeListener;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Map;

/**
 * A window: its name, its difficulty and its cells.
 */
class WindowView extends VBox {

    static final double LARGE = 66;
    static final double MEDIUM = 48;
    static final double SMALL = 32;

    private static final double GAP = 3;

    /**
     * What to do when a cell is chosen.
     */
    interface CellAction {
        void choose(int row, int column);
    }

    private final Label name = Texts.label("", "strong");
    private final Label difficulty = Texts.badge("", "quiet");
    private final HBox header = new HBox(6, name, difficulty);
    private final GridPane grid = new GridPane(GAP, GAP);
    private final double cellSize;
    private final CellAction action;
    private boolean scheme;
    private CellAction onLook = (row, column) -> {
    };
    private Runnable onLeave = () -> {
    };

    WindowView(double cellSize, CellAction action) {
        super(6);
        this.cellSize = cellSize;
        this.action = action;
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        grid.getStyleClass().add("grid");
        getChildren().addAll(header, grid);
        setMinWidth(USE_PREF_SIZE);
        setMaxSize(USE_PREF_SIZE, USE_PREF_SIZE);
    }

    /**
     * A window that is only looked at.
     */
    WindowView(double cellSize) {
        this(cellSize, (row, column) -> {
        });
    }

    /**
     * Leaves out the name and the difficulty, which matter only to who has chosen the window.
     */
    WindowView withoutHeader() {
        getChildren().setAll(grid);
        return this;
    }

    /**
     * Adds a button to the header.
     */
    void addButton(Button button) {
        header.getChildren().add(button);
    }

    /**
     * @param scheme true to draw the restrictions of all the cells, as if there were no dice.
     */
    void setScheme(boolean scheme) {
        this.scheme = scheme;
    }

    void update(WindowState window, WindowPatternCard.CellCondition selectable) {
        update(window, selectable, false);
    }

    /**
     * @param choosing true to fade the empty cells that can't be chosen.
     */
    void update(WindowState window, WindowPatternCard.CellCondition selectable, boolean choosing) {
        if (window == null) return;
        if (grid.getChildren().isEmpty()) build(window);
        name.setText(window.name());
        difficulty.setText("Difficoltà " + window.difficulty());
        for (int row = 0; row < window.rows().size(); row++) {
            List<CellState> cells = window.rows().get(row);
            for (int column = 0; column < cells.size(); column++) {
                CellState cell = cells.get(column);
                updateCell(cells.size() * row + column, scheme ? new CellState(null, cell.value(), cell.color()) : cell, selectable, row, column);
                boolean out = choosing && cells.get(column).die() == null && !selectable.test(row, column);
                Clickable.fade(grid.getChildren().get(cells.size() * row + column), out);
            }
        }
    }

    /**
     * Highlights a cell without making it a choice.
     *
     * @param index position of the cell, by row.
     */
    void mark(int index) {
        grid.getChildren().get(index).getStyleClass().add("marked");
    }

    /**
     * @param look  what to do when the player points at a cell, with the mouse or with the keyboard.
     * @param leave what to do when he stops.
     */
    void setOnLook(CellAction look, Runnable leave) {
        onLook = look;
        onLeave = leave;
    }

    private void watch(CellView cell, int row, int column) {
        ChangeListener<Boolean> change = (_, _, pointed) -> {
            if (pointed) onLook.choose(row, column);
            else onLeave.run();
        };
        cell.hoverProperty().addListener(change);
        cell.focusVisibleProperty().addListener(change);
    }

    /**
     * Shows in the cells the points that the die in hand would give.
     */
    void showGains(GameState state) {
        for (Node cell : grid.getChildren()) {
            ((CellView) cell).showGain(state.getGain(GridPane.getRowIndex(cell), GridPane.getColumnIndex(cell)));
        }
    }

    /**
     * Points out the dice that give the points of an objective, and fades the others.
     *
     * @param player    index of who has this window.
     * @param objective index of the objective, or -1 for none.
     */
    void showSources(GameState state, int player, int objective) {
        Map<Integer, String> marks = state.getSources(player, objective);
        for (int i = 0; i < grid.getChildren().size(); i++) {
            CellView cell = (CellView) grid.getChildren().get(i);
            cell.showSource(marks.get(i));
            if (state.knowsSources(player, objective)) Clickable.fade(cell, !marks.containsKey(i));
        }
    }

    private void updateCell(int index, CellState cell, WindowPatternCard.CellCondition selectable, int row, int column) {
        CellView view = (CellView) grid.getChildren().get(index);
        view.update(cell);
        view.setAccessibleText("Riga " + (row + 1) + ", colonna " + (column + 1));
        Clickable.set(view, selectable.test(row, column), () -> action.choose(row, column));
    }

    private void build(WindowState window) {
        int columns = window.rows().getFirst().size();
        for (int row = 0; row < window.rows().size(); row++) {
            for (int column = 0; column < columns; column++) {
                CellView cell = new CellView(cellSize);
                watch(cell, row, column);
                grid.add(cell, column, row);
            }
        }
        header.setPrefWidth(columns * (cellSize + GAP) - GAP);
        header.setMaxWidth(USE_PREF_SIZE);
    }
}
