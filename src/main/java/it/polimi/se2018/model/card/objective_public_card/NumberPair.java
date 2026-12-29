package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;

import java.util.List;

/**
 * Points for every pair of dice with two given values, anywhere in the window.
 *
 * @author Matteo Formentin
 */
public class NumberPair extends ObjectivePublicCard {
    private final int first;
    private final int second;

    NumberPair(int id, int first, int second) {
        super(id, "Coppie di " + first + " e " + second,
                "coppia formata da un " + first + " e un " + second + ", ovunque siano\n"
                        + "Con tre " + first + " e due " + second + " fai due coppie", 2);
        this.first = first;
        this.second = second;
    }

    @Override
    public List<List<Integer>> groups(WindowPatternCard window) {
        List<List<Integer>> values = DiceFeature.VALUE.positionsOfEach(window);
        return DiceFeature.oneOfEach(List.of(values.get(first - Dice.MIN_VALUE), values.get(second - Dice.MIN_VALUE)));
    }
}
