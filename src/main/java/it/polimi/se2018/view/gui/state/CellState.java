package it.polimi.se2018.view.gui.state;

import it.polimi.se2018.model.dice.DiceColor;

/**
 * A cell of a window.
 *
 * @param die   null if the cell is empty.
 * @param value value restriction, 0 if there is none.
 * @param color color restriction, null if there is none.
 */
public record CellState(Die die, int value, DiceColor color) {
}
