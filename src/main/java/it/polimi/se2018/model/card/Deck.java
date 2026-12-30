package it.polimi.se2018.model.card;

import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCards;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCardLoader;
import it.polimi.se2018.model.dice.DiceColor;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Random;

/**
 * The cards of one game, already shuffled. Every game has its own deck.
 *
 * @author Matteo Formentin
 */
public class Deck {
    private final Random random;
    private final Deque<ObjectivePublicCard> publicCards;
    private final Deque<ObjectivePrivateCard> privateCards;
    private final Deque<ToolCard> toolCards;
    private final Deque<WindowPatternCard> windowCards;

    public Deck(Random random) {
        this(random, List.of());
    }

    /**
     * @param customWindows windows to add to the ones of the game.
     */
    public Deck(Random random, List<WindowPatternCard> customWindows) {
        this.random = random;
        publicCards = shuffle(ObjectivePublicCards.all());
        privateCards = shuffle(Arrays.stream(DiceColor.values()).map(ObjectivePrivateCard::new).toList());
        toolCards = shuffle(ToolCards.all());
        List<WindowPatternCard> windows = new ArrayList<>(new WindowPatternCardLoader().loadCards());
        windows.addAll(customWindows);
        windowCards = shuffle(windows);
    }

    private <T> Deque<T> shuffle(Collection<T> cards) {
        List<T> shuffled = new ArrayList<>(cards);
        // written here because the libraries do it in different ways, and a game must be the same everywhere
        for (int i = shuffled.size(); i > 1; i--) Collections.swap(shuffled, i - 1, random.nextInt(i));
        return new ArrayDeque<>(shuffled);
    }

    public ObjectivePublicCard drawObjectivePublicCard() {
        return publicCards.pop();
    }

    public ObjectivePrivateCard drawObjectivePrivateCard() {
        return privateCards.pop();
    }

    public ToolCard drawToolCard() {
        return toolCards.pop();
    }

    public WindowPatternCard drawWindowPatternCard() {
        return windowCards.pop();
    }
}
