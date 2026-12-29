package it.polimi.se2018.exception.gameboard_exception.player_state_exception;

public class NoDiceInHandException extends PlayerException {
    public NoDiceInHandException() {
        super("Non hai dadi in mano");
    }
}
