package it.polimi.se2018.view.gui.state;

import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A window with its cells, by row and then by column.
 */
public record WindowState(String name, int difficulty, List<List<CellState>> rows) {

    static WindowState of(WindowPatternCard card) {
        List<List<CellState>> rows = Arrays.stream(card.getMatrix())
                .map(row -> Arrays.stream(row).map(WindowState::cell).toList())
                .toList();
        return new WindowState(card.getName(), card.getDifficulty(), rows);
    }

    private static CellState cell(Cell cell) {
        return new CellState(Die.of(cell.getDice()), cell.getValueRestriction(), cell.getColorRestriction());
    }

    WindowState with(int row, int column, CellState cell) {
        List<List<CellState>> newRows = new ArrayList<>(rows);
        List<CellState> newRow = new ArrayList<>(rows.get(row));
        newRow.set(column, cell);
        newRows.set(row, List.copyOf(newRow));
        return new WindowState(name, difficulty, List.copyOf(newRows));
    }
}
