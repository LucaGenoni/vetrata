package it.polimi.se2018.exception.gameboard_exception.window_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionAntiAdjacentViolatedException extends WindowRestriction {
    public RestrictionAntiAdjacentViolatedException() {
        super("Il dado non può toccare altri dadi");
    }
}
