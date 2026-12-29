package it.polimi.se2018.exception.gameboard_exception.window_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionAdjacentViolatedException extends WindowRestriction {
    public RestrictionAdjacentViolatedException() {
        super("Il dado deve toccare un altro dado, anche in diagonale");
    }
}
