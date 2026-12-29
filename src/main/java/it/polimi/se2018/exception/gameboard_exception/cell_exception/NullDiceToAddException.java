package it.polimi.se2018.exception.gameboard_exception.cell_exception;

/**
 * @author Luca Genoni
 */
public class NullDiceToAddException extends CellException {
    public NullDiceToAddException() {
        super("Nessun dado da inserire");
    }
}
