package it.polimi.se2018.model.dice;

import it.polimi.se2018.exception.gameboard_exception.tool_exception.ValueDiceWrongException;

import java.io.Serializable;
import java.util.Random;

/**
 * A die: its color never changes, its value does.
 *
 * @author Luca Genoni
 */
public class Dice implements Serializable {
    public static final int MIN_VALUE = 1;
    public static final int MAX_VALUE = 6;

    private final DiceColor color;
    private int value;

    public Dice(DiceColor color, int value) {
        this.color = color;
        this.value = value;
    }

    /**
     * Creates a die and rolls it.
     */
    public Dice(DiceColor color, Random random) {
        this.color = color;
        rollDice(random);
    }

    public Dice copy() {
        return new Dice(color, value);
    }

    public int getValue() {
        return value;
    }

    public void setValue(int value) throws ValueDiceWrongException {
        if (value < MIN_VALUE || value > MAX_VALUE) throw new ValueDiceWrongException();
        this.value = value;
    }

    public DiceColor getColor() {
        return color;
    }

    public void rollDice(Random random) {
        value = random.nextInt(MIN_VALUE, MAX_VALUE + 1);
    }

    /**
     * Turns the die upside down, the opposite faces of a die always add up to 7.
     */
    public void oppositeValue() {
        value = MIN_VALUE + MAX_VALUE - value;
    }

    /**
     * @param increase true to add 1 to the value, false to subtract 1.
     * @throws ValueDiceWrongException if a 6 would become 1 or a 1 would become 6.
     */
    public void increaseOrDecrease(boolean increase) throws ValueDiceWrongException {
        setValue(increase ? value + 1 : value - 1);
    }

    @Override
    public String toString() {
        return color + " " + value;
    }
}
