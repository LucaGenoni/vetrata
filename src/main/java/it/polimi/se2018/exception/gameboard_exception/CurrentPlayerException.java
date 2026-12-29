package it.polimi.se2018.exception.gameboard_exception;

import it.polimi.se2018.exception.GameException;

public class CurrentPlayerException extends GameException {
    public CurrentPlayerException() {
        super("Non è il tuo turno");
    }
}
