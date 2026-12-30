package it.polimi.se2018.model.dice;

import it.polimi.se2018.exception.gameboard_exception.NoDiceException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.ValueDiceWrongException;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class DiceTest {
    private final Random random = new Random(1);

    @Test
    void oppositeFacesAddUpToSeven() {
        for (int value = 1; value <= 6; value++) {
            Dice dice = new Dice(DiceColor.RED, value);
            dice.oppositeValue();
            assertEquals(7 - value, dice.getValue());
        }
    }

    @Test
    void valueStaysBetweenOneAndSix() throws ValueDiceWrongException {
        Dice dice = new Dice(DiceColor.RED, 6);
        assertThrows(ValueDiceWrongException.class, () -> dice.increaseOrDecrease(true));
        assertThrows(ValueDiceWrongException.class, () -> dice.setValue(7));
        assertThrows(ValueDiceWrongException.class, () -> dice.setValue(0));
        assertEquals(6, dice.getValue());
        dice.increaseOrDecrease(false);
        assertEquals(5, dice.getValue());
        dice.setValue(1);
        assertThrows(ValueDiceWrongException.class, () -> dice.increaseOrDecrease(false));
    }

    @Test
    void rollGivesEveryValue() {
        boolean[] seen = new boolean[7];
        Dice dice = new Dice(DiceColor.BLUE, random);
        for (int i = 0; i < 500; i++) {
            dice.rollDice(random);
            seen[dice.getValue()] = true;
        }
        for (int value = 1; value <= 6; value++) assertTrue(seen[value]);
    }

    @Test
    void bagHasEighteenDiceForEachColor() {
        BalancedFactoryDice bag = new BalancedFactoryDice(random);
        Map<DiceColor, Integer> count = new EnumMap<>(DiceColor.class);
        for (Dice dice = bag.createDice(); dice != null; dice = bag.createDice()) count.merge(dice.getColor(), 1, Integer::sum);
        for (DiceColor color : DiceColor.values()) assertEquals(18, count.get(color));
    }

    @Test
    void bagGrowsWithFiveAndSixPlayers() {
        int[] forColor = {0, 0, 18, 18, 18, 22, 26};
        for (int players = 2; players <= 6; players++) {
            BalancedFactoryDice bag = new BalancedFactoryDice(random, players);
            assertEquals(5 * forColor[players], bag.getNumberOfDice());
            Map<DiceColor, Integer> count = new EnumMap<>(DiceColor.class);
            for (Dice dice = bag.createDice(); dice != null; dice = bag.createDice()) count.merge(dice.getColor(), 1, Integer::sum);
            for (DiceColor color : DiceColor.values()) assertEquals(forColor[players], count.get(color));
        }
    }

    @Test
    void diePutBackCanBeDrawnAgain() {
        BalancedFactoryDice bag = new BalancedFactoryDice(random);
        while (bag.getNumberOfDice() > 0) bag.createDice();
        bag.removeDice(new Dice(DiceColor.GREEN, 3));
        assertEquals(DiceColor.GREEN, bag.createDice().getColor());
        assertNull(bag.createDice());
    }

    @Test
    void stackRefusesWrongPositionsAndCopiesItsDice() throws NoDiceException {
        DiceStack stack = new DiceStack();
        stack.add(new Dice(DiceColor.RED, 2));
        assertThrows(NoDiceException.class, () -> stack.getDice(-1));
        assertThrows(NoDiceException.class, () -> stack.getDice(1));
        DiceStack copy = stack.copy();
        stack.getDice(0).oppositeValue();
        assertEquals(2, copy.getDice(0).getValue());
    }
}
