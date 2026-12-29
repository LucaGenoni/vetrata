package it.polimi.se2018.exception.gameboard_exception;

import it.polimi.se2018.exception.GameException;

public class GameIsBlockedException extends GameException {
    public GameIsBlockedException() {
        super("La partita è ferma");
    }
}
