package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Notice;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.Locale;
import java.util.OptionalInt;

/**
 * What the player has to do now, the answer to the last move and the time left.
 */
class StatusBar extends HBox {
    private static final int LAST_SECONDS = 10;

    private final Label prompt = Texts.label("", "prompt");
    private final Label notice = Texts.label("");
    private final Label time = Texts.badge("", "time");

    StatusBar() {
        super(12);
        VBox texts = new VBox(2, prompt, notice);
        HBox.setHgrow(texts, Priority.ALWAYS);
        getChildren().addAll(texts, time);
    }

    void update(GameState state) {
        Notice last = state.getNotice();
        prompt.setText(state.getPrompt());
        notice.setText(last.text());
        notice.getStyleClass().setAll("label", "notice", last.kind().name().toLowerCase(Locale.ROOT));
        getStyleClass().setAll("status");
        if (state.isMyTurn()) getStyleClass().add("mine");
        updateTime(state);
    }

    void updateTime(GameState state) {
        OptionalInt seconds = state.getSecondsLeft();
        time.setVisible(seconds.isPresent());
        if (seconds.isEmpty()) return;
        time.setText(Texts.time(seconds.getAsInt()));
        time.getStyleClass().setAll("label", "badge", "time");
        if (seconds.getAsInt() <= LAST_SECONDS) time.getStyleClass().add("last");
        time.setAccessibleText("Tempo rimasto: " + Texts.count(seconds.getAsInt(), "secondo", "secondi"));
    }
}
