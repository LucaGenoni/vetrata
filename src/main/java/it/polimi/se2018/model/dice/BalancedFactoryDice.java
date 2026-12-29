package it.polimi.se2018.model.dice;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The dice bag of the game: 90 dice, 18 for each color.
 *
 * @author Luca Genoni
 */
public class BalancedFactoryDice implements FactoryDice {
    static final int DICE_FOR_COLOR = 18;

    private final Random random;
    private final List<DiceColor> bag = new ArrayList<>();

    public BalancedFactoryDice(Random random) {
        this.random = random;
        for (DiceColor color : DiceColor.values())
            for (int i = 0; i < DICE_FOR_COLOR; i++) bag.add(color);
    }

    public int getNumberOfDice() {
        return bag.size();
    }

    @Override
    public Dice createDice() {
        if (bag.isEmpty()) return null;
        return new Dice(bag.remove(random.nextInt(bag.size())), random);
    }

    @Override
    public void removeDice(Dice dice) {
        bag.add(dice.getColor());
    }
}
