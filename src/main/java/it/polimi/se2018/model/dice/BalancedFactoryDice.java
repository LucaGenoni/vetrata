package it.polimi.se2018.model.dice;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The dice bag of the game: 18 dice for each color up to 4 players, 22 with 5 and 26 with 6.
 *
 * @author Luca Genoni
 */
public class BalancedFactoryDice implements FactoryDice {
    static final int DICE_FOR_COLOR = 18;

    private final Random random;
    private final List<DiceColor> bag = new ArrayList<>();

    private static final int DICE_FOR_COLOR_FOR_EXTRA_PLAYER = 4;

    public BalancedFactoryDice(Random random) {
        this(random, 4);
    }

    public BalancedFactoryDice(Random random, int players) {
        this.random = random;
        int forColor = DICE_FOR_COLOR + DICE_FOR_COLOR_FOR_EXTRA_PLAYER * Math.max(0, players - 4);
        for (DiceColor color : DiceColor.values())
            for (int i = 0; i < forColor; i++) bag.add(color);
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
