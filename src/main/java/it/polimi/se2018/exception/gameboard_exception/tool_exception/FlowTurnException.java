package it.polimi.se2018.exception.gameboard_exception.tool_exception;

import it.polimi.se2018.exception.gameboard_exception.player_state_exception.PlayerException;

public class FlowTurnException extends PlayerException {
    public FlowTurnException() {
        super("Non puoi usare questa carta strumento in questo turno");
    }
}
