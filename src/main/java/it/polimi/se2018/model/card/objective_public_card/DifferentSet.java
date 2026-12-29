package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;

import java.util.List;

/**
 * Points for every set with one die for each color, or for each value, anywhere in the window.
 *
 * @author Matteo Formentin
 */
public class DifferentSet extends ObjectivePublicCard {
    private final DiceFeature feature;

    DifferentSet(int id, String name, String description, int point, DiceFeature feature) {
        super(id, name, description, point);
        this.feature = feature;
    }

    @Override
    public List<List<Integer>> groups(WindowPatternCard window) {
        return DiceFeature.oneOfEach(feature.positionsOfEach(window));
    }
}
