package it.polimi.se2018.model.card.window_pattern_card;

import it.polimi.se2018.exception.gameboard_exception.cell_exception.*;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.io.Serializable;

/**
 * A space of the window: it can hold one die and can ask for a value or for a color.
 *
 * @author Luca Genoni
 */
public class Cell implements Serializable {
    private final int valueRestriction;
    private final DiceColor colorRestriction;
    private Dice dice;

    /**
     * Creates an empty cell without restrictions.
     */
    public Cell() {
        this(null, 0, null);
    }

    /**
     * @param dice             the die in the cell, null if it's empty.
     * @param valueRestriction the value required, 0 for none.
     * @param colorRestriction the color required, null for none.
     */
    public Cell(Dice dice, int valueRestriction, DiceColor colorRestriction) {
        this.dice = dice;
        this.valueRestriction = valueRestriction;
        this.colorRestriction = colorRestriction;
    }

    Cell copy() {
        return new Cell(dice == null ? null : dice.copy(), valueRestriction, colorRestriction);
    }

    public int getValueRestriction() {
        return valueRestriction;
    }

    public DiceColor getColorRestriction() {
        return colorRestriction;
    }

    public Dice getDice() {
        return dice;
    }

    /**
     * Sets the die without any check, for the views that receive it with an event.
     */
    public void setDice(Dice dice) {
        this.dice = dice;
    }

    /**
     * @throws CellException if the cell is taken or if a restriction to check is violated.
     */
    public void insertDice(Dice newDice, boolean checkColorRestriction, boolean checkValueRestriction)
            throws CellException {
        if (newDice == null) throw new NullDiceToAddException();
        if (dice != null) throw new RestrictionCellOccupiedException();
        if (checkColorRestriction && colorRestriction != null && colorRestriction != newDice.getColor())
            throw new RestrictionCellColorViolatedException();
        if (checkValueRestriction && valueRestriction != 0 && valueRestriction != newDice.getValue())
            throw new RestrictionCellValueViolatedException();
        dice = newDice;
    }

    public Dice removeDice() throws NoDiceInThisCell {
        if (dice == null) throw new NoDiceInThisCell();
        Dice removed = dice;
        dice = null;
        return removed;
    }
}
