package it.polimi.se2018.exception.gameboard_exception.tool_exception;

import it.polimi.se2018.exception.gameboard_exception.player_state_exception.PlayerException;

public class RoundTrackIndexException extends PlayerException {
    public RoundTrackIndexException() {
        super("Il round non può essere selezionato");
    }
}
