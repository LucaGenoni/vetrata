package it.polimi.se2018.exception.gameboard_exception.window_exception;

/**
 * @author Luca Genoni
 */
public class IndexColumnOutOfWindowException extends WindowRestriction {
    public IndexColumnOutOfWindowException() {
        super("La colonna non esiste");
    }
}
