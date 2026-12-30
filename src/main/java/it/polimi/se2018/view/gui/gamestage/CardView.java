package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.CardState;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Locale;

/**
 * A card: its picture, its name, its cost or its points, its description.
 */
final class CardView extends HBox {

    private static final double PICTURE = 40;
    private static final String IN_USE = "in-use";
    private static final double NOW = 42;
    private static final String GAINING = "gaining";
    private static final String LOOKED_AT = "looked-at";

    private final Label status = Texts.label("", "card-status");

    private final Label gain = Texts.badge("", "gain");
    private final Label now = Texts.badge("", "points");
    private final HBox header = new HBox(8);
    private final VBox texts = new VBox(2);

    private final CardState card;
    private final Label badge;

    private CardView(CardState card, Label badge) {
        super(10);
        this.card = card;
        this.badge = badge;
        getStyleClass().add("card");
        Label name = Texts.label(card.name(), "strong");
        name.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(name, Priority.ALWAYS);
        header.getChildren().addAll(name, badge);
        texts.getChildren().addAll(header, Texts.label(card.description()));
        HBox.setHgrow(texts, Priority.ALWAYS);
        gain.setVisible(false);
        gain.setManaged(false);
        VBox left = new VBox(2, new Picture(card, PICTURE), gain);
        left.setAlignment(Pos.TOP_CENTER);
        getChildren().addAll(left, texts);
        setMinHeight(USE_PREF_SIZE);
    }

    static CardView toolCard(CardState card) {
        CardView view = new CardView(card, Texts.badge("Costo " + card.amount(), "cost"));
        view.texts.getChildren().add(view.status);
        return view;
    }

    /**
     * The times are always there, also at the beginning: they say that an objective can be reached again and again.
     *
     * @param points what the objective gives now.
     */
    void showPoints(int points) {
        if (!card.isSecret()) badge.setText(Texts.count(card.amount(), "punto", "punti") + " \u00d7 " + points / card.amount());
        now.setMinWidth(NOW);
        now.setText(Texts.signed(points));
        now.getStyleClass().setAll("label", "badge", points == 0 ? "no-points" : "points");
        now.setAccessibleText("Adesso vale " + Texts.count(points, "punto", "punti"));
        if (!header.getChildren().contains(now)) header.getChildren().add(now);
    }

    void setLookedAt(boolean lookedAt) {
        getStyleClass().remove(LOOKED_AT);
        if (lookedAt) getStyleClass().add(LOOKED_AT);
    }

    /**
     * The place of the number is always there, so nothing moves when it comes.
     *
     * @param points what the die in hand would add to the objective, 0 for nothing.
     */
    void showGain(int points) {
        getStyleClass().remove(GAINING);
        gain.setVisible(points != 0);
        if (points == 0) return;
        gain.setText(Texts.signed(points));
        getStyleClass().add(GAINING);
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
     * The private objective of a color has its color, the one of the cells has none.
     */
    static CardView objective(CardState card) {
        boolean colored = card.color() != null;
        CardView view = new CardView(card, colored
                ? Texts.badge("Segreto: " + Texts.colorName(card.color()).toLowerCase(Locale.ROOT), "color-badge")
                : card.isSecret() ? Texts.badge("Segreto", "quiet")
                : Texts.badge(Texts.count(card.amount(), "punto", "punti"), "quiet"));
        view.getStyleClass().add("objective");
        view.gain.setText(Texts.signed(0));
        view.gain.setManaged(true);
        if (colored) view.getStyleClass().add(Texts.colorStyle(card.color()));
        return view;
    }
}
