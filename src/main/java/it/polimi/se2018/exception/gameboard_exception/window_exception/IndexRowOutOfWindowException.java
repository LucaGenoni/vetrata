package it.polimi.se2018.exception.gameboard_exception.window_exception;

/**
 * @author Luca Genoni
 */
public class IndexRowOutOfWindowException extends WindowRestriction {
    public IndexRowOutOfWindowException() {
        super("La riga non esiste");
    }
}
