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

    /** With more players the colors and the windows are not enough. */
    private static final int SMALL_GAME = 4;

    public Deck(Random random) {
        this(random, List.of());
    }

    /**
     * @param customWindows windows to add to the ones of the game.
     */
    public Deck(Random random, List<WindowPatternCard> customWindows) {
        this(random, customWindows, SMALL_GAME);
    }

    /**
     * @param players with more than 4 the deck has also the secret objectives of the cells and more windows.
     */
    public Deck(Random random, List<WindowPatternCard> customWindows, int players) {
        this.random = random;
        publicCards = shuffle(ObjectivePublicCards.all());
        List<ObjectivePrivateCard> secrets = new ArrayList<>(Arrays.stream(DiceColor.values()).map(ObjectivePrivateCard::new).toList());
        if (players > SMALL_GAME) Arrays.stream(ObjectivePrivateCard.Cells.values()).map(ObjectivePrivateCard::new).forEach(secrets::add);
        privateCards = shuffle(secrets);
        toolCards = shuffle(ToolCards.all());
        WindowPatternCardLoader loader = new WindowPatternCardLoader();
        List<WindowPatternCard> windows = new ArrayList<>(loader.loadCards());
        if (players > SMALL_GAME) windows.addAll(loader.loadLargeGameCards());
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
