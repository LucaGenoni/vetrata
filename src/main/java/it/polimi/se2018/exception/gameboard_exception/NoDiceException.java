package it.polimi.se2018.exception.gameboard_exception;

import it.polimi.se2018.exception.GameException;

public class NoDiceException extends GameException {
    public NoDiceException() {
        super("Non c'è un dado per fare questa mossa");
    }
}
