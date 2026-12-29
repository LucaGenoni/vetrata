package it.polimi.se2018.view.gui.gamestage;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;

/**
 * The rules of the game, a sentence and a film for each page, laid over the scene. The game goes on behind it.
 */
public class Guide extends StackPane {
    private static final double WIDTH = 520;

    private final Pane root;
    private final List<Node> pages = new ArrayList<>();
    private final List<Film> films = new ArrayList<>();
    private final Label number = Texts.label("", "muted");
    private final Button previous = Texts.button("Indietro", () -> show(-1));
    private final Button next = Texts.button("Avanti", () -> show(1));
    private int current;

    private Guide(Pane root) {
        this.root = root;
        getStyleClass().add("veil");
        for (GuideBook.Page page : GuideBook.pages()) {
            Film film = new Film(page.scene());
            films.add(film);
            pages.add(new VBox(14, Texts.label(page.title(), "title"), Texts.label(page.text()), film));
        }
        // all the pages are in the same place, so the buttons do not move from one to another
        StackPane book = new StackPane();
        book.setAlignment(Pos.TOP_LEFT);
        book.getChildren().addAll(pages);
        next.getStyleClass().add("primary");
        next.setDefaultButton(true);
        Button close = Texts.button("Chiudi", this::close);
        close.setCancelButton(true);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox buttons = new HBox(8, number, space, close, previous, next);
        buttons.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(16, book, buttons);
        box.getStyleClass().add("form");
        box.setMaxSize(WIDTH, Region.USE_PREF_SIZE);
        getChildren().add(box);
        // also when the whole scene is changed under the guide
        sceneProperty().addListener((_, _, scene) -> {
            if (scene == null) films.forEach(Film::stop);
        });
    }

    /**
     * Opens the guide, unless it is already open.
     */
    public static void open(Pane root) {
        if (root.getChildren().stream().anyMatch(Guide.class::isInstance)) return;
        Guide guide = new Guide(root);
        root.getChildren().add(guide);
        guide.show(0);
    }

    private void close() {
        root.getChildren().remove(this);
    }

    private void show(int step) {
        if (current + step == pages.size()) {
            close();
            return;
        }
        films.get(current).stop();
        current += step;
        for (int i = 0; i < pages.size(); i++) pages.get(i).setVisible(i == current);
        number.setText((current + 1) + " di " + pages.size());
        previous.setDisable(current == 0);
        next.setText(current == pages.size() - 1 ? "Ho capito" : "Avanti");
        films.get(current).play();
    }
}
