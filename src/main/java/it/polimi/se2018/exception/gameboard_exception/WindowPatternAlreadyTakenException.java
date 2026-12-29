package it.polimi.se2018.exception.gameboard_exception;

import it.polimi.se2018.exception.GameException;

public class WindowPatternAlreadyTakenException extends GameException {
    public WindowPatternAlreadyTakenException() {
        super("Hai già scelto la tua vetrata");
    }
}
