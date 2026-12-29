package it.polimi.se2018.exception.gameboard_exception.player_state_exception;

public class AlreadyUseToolCardException extends PlayerException {
    public AlreadyUseToolCardException() {
        super("Hai già usato una carta strumento in questo turno");
    }
}
