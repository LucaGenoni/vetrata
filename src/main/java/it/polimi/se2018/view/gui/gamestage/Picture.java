package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.utils.Resources;
import it.polimi.se2018.view.gui.state.CardState;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.scene.transform.Scale;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * The drawing of what a card does. The shapes are in a file shared with the web page.
 */
class Picture extends Pane {

    private static final String FILE = "web/pictures.json";
    private static final double UNITS = 48;
    private static final double CORNER = 0.28;
    // a die that shows only its color has the shade of the middle
    private static final long MIDDLE = 3;
    private static final Map<?, ?> SHAPES = load();

    Picture(CardState card, double size) {
        String secret = card.color() == null ? "" : card.color().name();
        Group group = new Group();
        if (SHAPES.get(card.picture()) instanceof List<?> shapes) {
            for (Object shape : shapes) group.getChildren().add(draw((List<?>) shape, secret));
        }
        group.getTransforms().add(new Scale(size / UNITS, size / UNITS));
        group.setManaged(false);
        getChildren().add(group);
        setMinSize(size, size);
        setMaxSize(size, size);
        getStyleClass().add("picture");
    }

    private static Map<?, ?> load() {
        try (Reader reader = new InputStreamReader(Resources.open(FILE), StandardCharsets.UTF_8)) {
            return (Map<?, ?>) new JSONParser().parse(reader);
        } catch (IOException | ParseException ex) {
            throw new IllegalStateException("Pictures not readable", ex);
        }
    }

    /**
     * @return the cards that have a picture.
     */
    static Set<String> names() {
        return SHAPES.keySet().stream().map(String.class::cast).collect(Collectors.toSet());
    }

    private static Node draw(List<?> shape, String secret) {
        return switch ((String) shape.getFirst()) {
            case "die" -> square(shape, "die", secret);
            case "cell" -> square(shape, "place", secret);
            case "fill" -> path(shape, "die", style(shape.get(2), secret), "v" + MIDDLE);
            default -> path(shape, "stroke");
        };
    }

    private static Node square(List<?> shape, String kind, String secret) {
        double size = number(shape, 3);
        long value = (Long) shape.get(5);
        Rectangle face = new Rectangle(size, size);
        face.setArcWidth(size * CORNER);
        face.setArcHeight(size * CORNER);
        face.getStyleClass().add("face");
        Group group = new Group(face);
        if (value > 0) group.getChildren().add(new Pips((int) value, size, size));
        group.getStyleClass().addAll(kind, style(shape.get(4), secret), "v" + (value > 0 ? value : MIDDLE));
        group.setTranslateX(number(shape, 1));
        group.setTranslateY(number(shape, 2));
        return group;
    }

    private static Node path(List<?> shape, String... styles) {
        SVGPath path = new SVGPath();
        path.setContent((String) shape.get(1));
        path.getStyleClass().add("face");
        Group group = new Group(path);
        group.getStyleClass().addAll(styles);
        return group;
    }

    private static String style(Object color, String secret) {
        return (color.equals("SECRET") ? secret : (String) color).toLowerCase(Locale.ROOT);
    }

    private static double number(List<?> shape, int index) {
        return ((Long) shape.get(index)).doubleValue();
    }
}
