package it.polimi.se2018.exception.gameboard_exception.window_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionColorViolatedException extends WindowRestriction {
    public RestrictionColorViolatedException() {
        super("C'è un dado dello stesso colore accanto");
    }
}
