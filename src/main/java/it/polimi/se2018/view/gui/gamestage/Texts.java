package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.GameState;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;

import java.util.Locale;

/**
 * Words of the scene, and the nodes that hold them. A label is always as tall as its text.
 */
public final class Texts {

    private Texts() {
    }

    public static Label label(String text, String... styleClasses) {
        Label label = new Label(text);
        label.getStyleClass().addAll(styleClasses);
        label.setWrapText(true);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    /**
     * A short label that is never cut, whatever is next to it.
     */
    static Label badge(String text, String styleClass) {
        Label label = new Label(text);
        label.getStyleClass().addAll("badge", styleClass);
        label.setMinSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        return label;
    }

    public static Button button(String text, Runnable action) {
        Button button = new Button(text);
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(event -> action.run());
        return button;
    }

    /**
     * @return the time as minutes and seconds, like 1:05.
     */
    static String time(int seconds) {
        return "%d:%02d".formatted(seconds / 60, seconds % 60);
    }

    /**
     * @return the number with its sign, also when it is positive.
     */
    static String signed(int number) {
        return number > 0 ? "+" + number : Integer.toString(number).replace('-', '\u2212');
    }

    /**
     * @return true with 5 or 6 players, when the parts of the table must take less room.
     */
    static boolean isCrowd(GameState state) {
        return state.getPlayers().size() > 4;
    }

    /**
     * @return the place in the partial ranking and the points, like 2° con 14 punti.
     */
    static String standing(GameState state, int player) {
        Integer points = state.getPlayers().get(player).publicPoints();
        return points == null ? "" : state.getPosition(player) + "\u00b0 con "
                + Integer.toString(points).replace('-', '\u2212') + (points == 1 ? " punto" : " punti");
    }

    public static String count(int number, String one, String many) {
        return number + " " + (number == 1 ? one : many);
    }

    static String colorName(DiceColor color) {
        return Die.colorName(color);
    }

    /**
     * The English initial, because in Italian green and purple start with the same letter.
     */
    static String colorSign(DiceColor color) {
        return color.name().substring(0, 1);
    }

    /**
     * @return the class of the style sheet that gives the color.
     */
    static String colorStyle(DiceColor color) {
        return color.name().toLowerCase(Locale.ROOT);
    }
}
