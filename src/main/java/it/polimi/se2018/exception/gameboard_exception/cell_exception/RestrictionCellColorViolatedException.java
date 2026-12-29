package it.polimi.se2018.exception.gameboard_exception.cell_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionCellColorViolatedException extends CellException {
    public RestrictionCellColorViolatedException() {
        super("La casella richiede un dado di un altro colore");
    }
}
