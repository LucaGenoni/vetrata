package it.polimi.se2018.exception.gameboard_exception.cell_exception;

import it.polimi.se2018.exception.gameboard_exception.window_exception.WindowRestriction;

/**
 * @author Luca Genoni
 */
public abstract class CellException extends WindowRestriction {
    CellException(String message) {
        super(message);
    }
}
