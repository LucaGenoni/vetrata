package it.polimi.se2018.exception.gameboard_exception.player_state_exception;

public class AlreadyPlaceANewDiceException extends PlayerException {
    public AlreadyPlaceANewDiceException() {
        super("Hai già piazzato un dado in questo turno");
    }
}
