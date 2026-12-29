package it.polimi.se2018.exception.gameboard_exception.cell_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionCellOccupiedException extends CellException {
    public RestrictionCellOccupiedException() {
        super("La casella è già occupata");
    }
}
