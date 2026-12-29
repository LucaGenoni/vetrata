package it.polimi.se2018.exception.effect_exception;

import it.polimi.se2018.exception.GameException;

public class NumberInfoWrongException extends GameException {
    public NumberInfoWrongException() {
        super("Risposta non valida");
    }
}
