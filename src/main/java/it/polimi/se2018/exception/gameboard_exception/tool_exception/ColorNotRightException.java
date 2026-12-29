package it.polimi.se2018.exception.gameboard_exception.tool_exception;

import it.polimi.se2018.exception.gameboard_exception.player_state_exception.PlayerException;

public class ColorNotRightException extends PlayerException {
    public ColorNotRightException() {
        super("Il dado non è del colore scelto sul tracciato dei round");
    }
}
