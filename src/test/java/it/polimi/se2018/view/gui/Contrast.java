package it.polimi.se2018.view.gui;

import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.shape.Shape;
import javafx.scene.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

/**
 * Finds the texts that can't be read because their color is too near to the one behind them, with the measure of the
 * accessibility guidelines (WCAG 2, level AA).
 */
final class Contrast {

    static final double NORMAL = 4.5;
    private static final double LARGE = 3;
    private static final double LARGE_SIZE = 24;
    private static final double LARGE_BOLD_SIZE = 18.5;

    private Contrast() {
    }

    static List<String> tooLow(Parent root) {
        root.applyCss();
        List<String> found = new ArrayList<>();
        texts(root).filter(text -> !text.getText().isBlank()).filter(Contrast::matters).forEach(text -> {
            Color back = behind(text);
            double contrast = text.getFill() instanceof Color color ? of(over(color, back), back) : 0;
            if (contrast < wanted(text)) found.add("%s: %s on %s, %.1f".formatted(text.getText(), text.getFill(), back, contrast));
        });
        return found;
    }

    private static Stream<Text> texts(Node node) {
        if (!node.isVisible()) return Stream.empty();
        if (node instanceof Text text) return Stream.of(text);
        return node instanceof Parent parent ? parent.getChildrenUnmodifiable().stream().flatMap(Contrast::texts) : Stream.empty();
    }

    /**
     * What can't be used, or is faded on purpose while something else is chosen, does not have to stand out.
     */
    private static boolean matters(Text text) {
        for (Node node = text; node != null; node = node.getParent()) {
            if (node.isDisabled() || node.getStyleClass().contains("out")) return false;
        }
        return true;
    }

    private static double wanted(Text text) {
        double size = text.getFont().getSize();
        boolean bold = text.getFont().getStyle().contains("Bold");
        return size >= LARGE_SIZE || bold && size >= LARGE_BOLD_SIZE ? LARGE : NORMAL;
    }

    private static Color behind(Text text) {
        List<Node> parents = new ArrayList<>();
        for (Node node = text.getParent(); node != null; node = node.getParent()) parents.addFirst(node);
        Color color = Color.WHITE;
        for (Node node : parents) {
            if (node instanceof Region region && region.getBackground() != null) {
                for (BackgroundFill fill : region.getBackground().getFills()) {
                    if (fill.getFill() instanceof Color paint) color = over(paint, color);
                }
            }
            // the face of a die is not a background but a shape under the text
            if (node.getStyleClass().contains("die") && node.lookup(".face") instanceof Shape face && face.getFill() instanceof Color paint) {
                color = over(paint, color);
            }
        }
        return color;
    }

    private static Color over(Color front, Color back) {
        return back.interpolate(Color.color(front.getRed(), front.getGreen(), front.getBlue()), front.getOpacity());
    }

    static double of(Color one, Color other) {
        double a = light(one);
        double b = light(other);
        return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05);
    }

    private static double light(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen()) + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double part) {
        return part <= 0.04045 ? part / 12.92 : Math.pow((part + 0.055) / 1.055, 2.4);
    }
}
