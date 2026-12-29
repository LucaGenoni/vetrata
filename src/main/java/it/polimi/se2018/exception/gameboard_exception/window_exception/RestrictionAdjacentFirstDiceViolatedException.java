package it.polimi.se2018.exception.gameboard_exception.window_exception;

/**
 * @author Luca Genoni
 */
public class RestrictionAdjacentFirstDiceViolatedException extends WindowRestriction {
    public RestrictionAdjacentFirstDiceViolatedException() {
        super("Il primo dado va piazzato sul bordo della vetrata");
    }
}
