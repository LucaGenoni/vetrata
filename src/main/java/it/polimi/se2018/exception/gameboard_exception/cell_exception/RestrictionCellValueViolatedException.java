package it.polimi.se2018.exception.gameboard_exception.cell_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionCellValueViolatedException extends CellException {
    public RestrictionCellValueViolatedException() {
        super("La casella richiede un dado di un altro valore");
    }
}
