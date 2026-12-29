package it.polimi.se2018.exception.gameboard_exception.tool_exception;

import it.polimi.se2018.exception.gameboard_exception.player_state_exception.PlayerException;

public class NoEnoughTokenException extends PlayerException {
    public NoEnoughTokenException() {
        super("Non hai abbastanza segnalini favore");
    }
}
