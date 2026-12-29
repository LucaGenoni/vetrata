package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Notice;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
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

    private final Button pause;
    private boolean onBreak;

    StatusBar(PlayerActions actions) {
        super(12);
        setAlignment(Pos.TOP_LEFT);
        pause = Texts.button("", () -> actions.changeBreak(!onBreak));
        VBox texts = new VBox(2, prompt, notice);
        HBox.setHgrow(texts, Priority.ALWAYS);
        getChildren().addAll(texts, time, pause);
    }

    void update(GameState state) {
        Notice last = state.getNotice();
        prompt.setText(state.getPrompt());
        notice.setText(last.text());
        notice.getStyleClass().setAll("label", "notice", last.kind().name().toLowerCase(Locale.ROOT));
        getStyleClass().setAll("status");
        if (state.isOnBreak()) getStyleClass().add("break");
        else if (state.isMyTurn()) getStyleClass().add("mine");
        onBreak = state.isOnBreak();
        pause.setText(onBreak ? "Riprendi" : "Pausa");
        pause.setVisible(state.canChangeBreak());
        pause.setManaged(state.canChangeBreak());
        pause.getStyleClass().remove("primary");
        if (state.isOnBreak()) pause.getStyleClass().add("primary");
        updateTime(state);
    }

    /**
     * @param text where the points of a die come from. It never covers an error.
     */
    void explain(String text) {
        if (!notice.getStyleClass().contains("info")) return;
        notice.setText(text);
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
