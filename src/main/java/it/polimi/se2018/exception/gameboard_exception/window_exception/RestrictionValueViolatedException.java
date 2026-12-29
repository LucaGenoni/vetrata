package it.polimi.se2018.exception.gameboard_exception.window_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionValueViolatedException extends WindowRestriction {
    public RestrictionValueViolatedException() {
        super("C'è un dado dello stesso valore accanto");
    }
}
