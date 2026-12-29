package it.polimi.se2018.exception.gameboard_exception.tool_exception;

import it.polimi.se2018.exception.GameException;

public class ValueDiceWrongException extends GameException {
    public ValueDiceWrongException() {
        super("Il dado non può avere questo valore");
    }
}
