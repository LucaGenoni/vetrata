package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.CardState;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Locale;

/**
 * A card: its name, its cost or its points, its description.
 */
final class CardView extends VBox {

    private static final String IN_USE = "in-use";

    private final Label status = Texts.label("", "card-status");

    private CardView(CardState card, Label badge) {
        super(2);
        getStyleClass().add("card");
        Label name = Texts.label(card.name(), "strong");
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        getChildren().addAll(new HBox(8, name, badge), Texts.label(card.description()));
        setMinHeight(USE_PREF_SIZE);
    }

    static CardView toolCard(CardState card) {
        CardView view = new CardView(card, Texts.badge("Costo " + card.amount(), "cost"));
        view.getChildren().add(view.status);
        return view;
    }

    /**
     * Says if the card can be used. The line is always there, so the cards don't move when it changes.
     */
    void setStatus(String text, String style) {
        status.setText(text);
        status.getStyleClass().setAll("label", "card-status", style);
        getStyleClass().remove(IN_USE);
        if (style.equals(IN_USE)) getStyleClass().add(IN_USE);
    }

    /**
     * Only the private objective has a color.
     */
    static CardView objective(CardState card) {
        if (card.color() == null) return new CardView(card, Texts.badge(Texts.count(card.amount(), "punto", "punti"), "quiet"));
        CardView view = new CardView(card, Texts.badge("Segreto: " + Texts.colorName(card.color()).toLowerCase(Locale.ROOT), "color-badge"));
        view.getStyleClass().add(Texts.colorStyle(card.color()));
        return view;
    }
}
