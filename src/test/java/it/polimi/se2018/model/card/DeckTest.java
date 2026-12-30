package it.polimi.se2018.model.card;

import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCardLoader;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

class DeckTest {

    @Test
    void upToFourPlayersThereAreOnlyTheColorsAndTheFirstWindows() {
        for (int players = 2; players <= 4; players++) {
            Deck deck = new Deck(new Random(players), List.of(), players);
            List<ObjectivePrivateCard> secrets = draw(deck::drawObjectivePrivateCard);
            assertEquals(5, secrets.size());
            assertTrue(secrets.stream().allMatch(card -> card.getDiceColor() != null));
            assertEquals(24, draw(deck::drawWindowPatternCard).size());
        }
    }

    @Test
    void withFiveOrSixThereAreAlsoTheCellsAndMoreWindows() {
        Set<String> extra = names(new WindowPatternCardLoader().loadLargeGameCards());
        for (int players = 5; players <= 6; players++) {
            Deck deck = new Deck(new Random(players), List.of(), players);
            List<ObjectivePrivateCard> secrets = draw(deck::drawObjectivePrivateCard);
            assertEquals(11, secrets.stream().map(ObjectivePrivateCard::getId).distinct().count());
            assertEquals(11, secrets.stream().map(ObjectivePrivateCard::getName).distinct().count());
            List<WindowPatternCard> windows = draw(deck::drawWindowPatternCard);
            assertEquals(36, windows.size());
            assertTrue(names(windows).containsAll(extra));
        }
    }

    @Test
    void theCellsOfTheSecretObjectivesAreFourAndAllDifferent() {
        for (ObjectivePrivateCard.Cells cells : ObjectivePrivateCard.Cells.values()) {
            assertEquals(4, cells.positions().stream().distinct().count());
            assertTrue(cells.positions().stream().allMatch(position -> position >= 0 && position < 20));
        }
        assertEquals(6, Arrays.stream(ObjectivePrivateCard.Cells.values()).map(cells -> Set.copyOf(cells.positions())).distinct().count());
    }

    private static Set<String> names(List<WindowPatternCard> windows) {
        return windows.stream().map(WindowPatternCard::getName).collect(Collectors.toSet());
    }

    private interface Draw<T> {
        T next();
    }

    private static <T> List<T> draw(Draw<T> deck) {
        List<T> cards = new ArrayList<>();
        try {
            while (true) cards.add(deck.next());
        } catch (NoSuchElementException end) {
            return cards;
        }
    }
}
