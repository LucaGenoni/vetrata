package it.polimi.se2018.exception.gameboard_exception.player_state_exception;

public class AlreadyDrawANewDiceException extends PlayerException {
    public AlreadyDrawANewDiceException() {
        super("Hai già scelto un dado dalla riserva in questo turno");
    }
}
