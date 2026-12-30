package it.polimi.se2018.view.gui.state;

import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.dice.DiceColor;

/**
 * What is written on a card.
 *
 * @param picture name of its drawing in pictures.json.
 * @param amount cost of a tool card or points of a public objective, 0 for a private objective.
 * @param color  color of a private objective of a color, null for the other cards.
 */
public record CardState(String picture, String name, String description, int amount, DiceColor color) {

    static CardState of(ToolCard card) {
        return new CardState("tool-" + card.getId(), card.getName(), clean(card.getDescription()), card.getFavorToken(), null);
    }

    static CardState of(ObjectivePublicCard card) {
        return new CardState("goal-" + card.getId(), card.getName(), clean(card.getDescription()), card.getPoint(), null);
    }

    static CardState of(ObjectivePrivateCard card) {
        String picture = card.getDiceColor() == null ? "secret-" + card.getId() : "secret";
        return new CardState(picture, card.getName(), clean(card.getDescription()), 0, card.getDiceColor());
    }

    /**
     * @return true for a private objective.
     */
    public boolean isSecret() {
        return picture.startsWith("secret");
    }

    CardState withAmount(int newAmount) {
        return new CardState(picture, name, description, newAmount, color);
    }

    /**
     * The descriptions of the deck hold repeated spaces, which would show as holes in the text.
     */
    private static String clean(String text) {
        return text == null ? "" : text.replaceAll("[ \\t]+", " ").replaceAll(" ?\\n ?", "\n").strip();
    }
}
