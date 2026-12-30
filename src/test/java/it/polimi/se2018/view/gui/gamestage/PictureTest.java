package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.model.card.Deck;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PictureTest {

    @Test
    void everyCardHasItsPicture() {
        Set<String> cards = new TreeSet<>(Set.of("secret"));
        Deck deck = new Deck(new Random(1));
        for (int i = 0; i < 12; i++) cards.add("tool-" + deck.drawToolCard().getId());
        for (int i = 0; i < 10; i++) cards.add("goal-" + deck.drawObjectivePublicCard().getId());
        for (ObjectivePrivateCard.Cells cells : ObjectivePrivateCard.Cells.values())
            cards.add("secret-" + new ObjectivePrivateCard(cells).getId());
        assertEquals(cards, new TreeSet<>(Picture.names()));
    }
}
