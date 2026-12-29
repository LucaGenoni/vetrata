package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.state.CardState;
import it.polimi.se2018.view.gui.state.CellState;
import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.WindowState;
import javafx.animation.Animation;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.application.Platform;
import javafx.geometry.Bounds;
import javafx.geometry.HPos;
import javafx.geometry.Point2D;
import javafx.geometry.Pos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Priority;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Circle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A small film of the guide: dice that go to the window, with a tick or a cross. It goes round until it is stopped.
 * The page on the web plays the same ones.
 */
class Film extends VBox {

    private static final double FLIGHT = 650;
    private static final double READING = 1900;
    private static final double SCORE = READING + 400;
    private static final double REST = 2200;
    private static final double START = 700;
    private static final double CELL = 44;
    private static final double DIE = 38;
    private static final double STAGE_HEIGHT = 212;
    private static final double SIDE_WIDTH = 170;
    private static final double DRAWING = 40;
    private static final String NOW = "now";
    private static final String SELECTABLE = "selectable";

    private final Map<?, ?> scene;
    private final StackPane stage = new StackPane();
    private final Pane above = new Pane();
    private final Label caption = Texts.label("", "strong");
    private final Button toggle = Texts.button("Ferma", this::toggle);
    private Animation running;

    private WindowView view;
    private CellState[][] cells;
    private final List<StackPane> dice = new ArrayList<>();
    private Node card;
    private Label tokens;
    private Label total;
    private Label gain;
    private int left;
    private int sum;
    private final int[][] placed = new int[10][];
    private final List<VBox> turns = new ArrayList<>();
    private GridPane ranking;

    Film(Map<?, ?> scene) {
        this.scene = scene;
        getStyleClass().add("film");
        stage.setAlignment(Pos.TOP_LEFT);
        stage.setMinHeight(STAGE_HEIGHT);
        above.setMouseTransparent(true);
        caption.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(caption, Priority.ALWAYS);
        HBox line = new HBox(12, caption, toggle);
        line.setAlignment(Pos.CENTER_LEFT);
        getChildren().addAll(stage, line);
        setAccessibleText(steps().stream().map(step -> (String) step.get("say")).collect(Collectors.joining(". ")));
        build();
    }

    void play() {
        stop();
        toggle.setText("Ferma");
        build();
        after(START, () -> run(0));
    }

    void stop() {
        if (running != null) running.stop();
        running = null;
        toggle.setText("Riparti");
    }

    private void toggle() {
        if (running == null) play();
        else stop();
    }

    private List<Map<?, ?>> steps() {
        return GuideBook.list(scene, "steps").stream().<Map<?, ?>>map(step -> (Map<?, ?>) step).toList();
    }

    private void after(double milliseconds, Runnable next) {
        start(new PauseTransition(Duration.millis(milliseconds)), next);
    }

    private void start(Animation animation, Runnable next) {
        running = animation;
        animation.setOnFinished(_ -> next.run());
        animation.play();
    }

    //------------------------------------------------------------------------------------------------------------------
    // WHAT IS ON THE STAGE
    //------------------------------------------------------------------------------------------------------------------

    private void build() {
        above.getChildren().clear();
        dice.clear();
        turns.clear();
        sum = 0;
        left = GuideBook.number(scene, "tokens");
        caption.setText(" ");
        caption.getStyleClass().remove("wrong");
        Node content;
        if (scene.containsKey("round")) content = roundPath();
        else if (scene.containsKey("ranking")) content = rankingTable((Map<?, ?>) scene.get("ranking"));
        else content = table();
        stage.getChildren().setAll(content, above);
    }

    private Node table() {
        cells = GuideBook.window(scene);
        view = new WindowView(CELL).withoutHeader();
        showWindow();
        VBox side = new VBox(12);
        side.setPrefWidth(SIDE_WIDTH);
        card = null;
        if (scene.containsKey("card")) {
            card = new StackPane(new Picture(new CardState("tool-" + scene.get("card"), "", "", 0, null), 48));
            card.getStyleClass().addAll("card", SELECTABLE);
            side.getChildren().add(new Group(card));
        }
        FlowPane reserve = new FlowPane(6, 6);
        for (Object die : GuideBook.list(scene, "reserve")) dice.add(new StackPane(new DieView(GuideBook.die((String) die), DIE)));
        reserve.getChildren().addAll(dice);
        if (!dice.isEmpty()) side.getChildren().add(reserve);
        tokens = Texts.label(left < 0 ? "" : Texts.count(left, "segnalino", "segnalini"));
        if (left >= 0) side.getChildren().add(tokens);
        total = Texts.label("0 punti", "name");
        gain = Texts.badge("", "points");
        gain.setVisible(false);
        if (scene.containsKey("total")) side.getChildren().addAll(total, gain);
        return new HBox(24, view, side);
    }

    private void showWindow() {
        view.update(new WindowState("", 0, Arrays.stream(cells).map(Arrays::asList).toList()), (_, _) -> false);
    }

    /**
     * The turns of a round: a line that goes to the last player, and one that comes back under it.
     */
    private Node roundPath() {
        List<?> names = GuideBook.list(scene, "round");
        GridPane grid = new GridPane(8, 14);
        VBox[] nodes = new VBox[names.size() * 2];
        for (int i = 0; i < nodes.length; i++) {
            boolean back = i >= names.size();
            int player = back ? nodes.length - 1 - i : i;
            StackPane place = new StackPane();
            place.getStyleClass().add("turn-die");
            place.setMinSize(DIE + 2, DIE + 2);
            place.setMaxSize(DIE + 2, DIE + 2);
            nodes[i] = new VBox(6, Texts.label((i + 1) + ". " + names.get(player), "strong"), place);
            nodes[i].getStyleClass().add("turn");
            nodes[i].setAlignment(Pos.CENTER);
            nodes[i].setMinWidth(96);
            grid.add(nodes[i], player * 2, back ? 1 : 0);
            if (player < names.size() - 1) grid.add(drawing(back ? "left" : "right", "arrow", 24), player * 2 + 1, back ? 1 : 0);
        }
        grid.add(drawing("turn", "arrow", 40), names.size() * 2 - 1, 0, 1, 2);
        turns.addAll(List.of(nodes));
        return grid;
    }

    private Node rankingTable(Map<?, ?> content) {
        ranking = new GridPane(0, 0);
        List<?> names = GuideBook.list(content, "names");
        List<?> rows = GuideBook.list(content, "rows");
        for (int row = 0; row <= rows.size(); row++) {
            List<?> values = row == 0 ? names : (List<?>) rows.get(row - 1);
            for (int i = 0; i < values.size(); i++) {
                Label label = Texts.label(values.get(i).toString(), "name");
                label.setGraphicTextGap(8);
                StackPane cell = new StackPane(label);
                cell.getStyleClass().add("rank");
                cell.setMinSize(i == 0 && row > 0 ? 160 : 140, 48);
                GridPane.setHalignment(cell, HPos.CENTER);
                ranking.add(cell, row == 0 ? i + 1 : i, row);
            }
        }
        return ranking;
    }

    private static Node drawing(String name, String style, double size) {
        SVGPath path = new SVGPath();
        path.setContent(GuideBook.drawing(name));
        path.getStyleClass().add(style);
        path.setScaleX(size / DRAWING);
        path.setScaleY(size / DRAWING);
        return new Group(path);
    }

    private static Node verdict(boolean good) {
        Circle circle = new Circle(20, 20, 18);
        circle.getStyleClass().add("disc");
        SVGPath sign = new SVGPath();
        sign.setContent(GuideBook.drawing(good ? "yes" : "no"));
        sign.getStyleClass().add("sign");
        Group group = new Group(circle, sign);
        group.getStyleClass().addAll("verdict", good ? "yes" : "no");
        group.setScaleX(0.75);
        group.setScaleY(0.75);
        return group;
    }

    //------------------------------------------------------------------------------------------------------------------
    // STEPS
    //------------------------------------------------------------------------------------------------------------------

    private void run(int index) {
        List<Map<?, ?>> steps = steps();
        if (index == steps.size()) {
            after(REST, this::play);
            return;
        }
        Map<?, ?> step = steps.get(index);
        Runnable next = () -> run(index + 1);
        caption.setText((String) step.get("say"));
        caption.getStyleClass().remove("wrong");
        if (Boolean.FALSE.equals(step.get("ok"))) caption.getStyleClass().add("wrong");
        if (step.containsKey("die")) place(step, next);
        else if (step.containsKey("back")) takeBack(GuideBook.number(step, "back"), () -> after(READING, next));
        else if (step.containsKey("use")) turnOver(step, next);
        else if (step.containsKey("points")) score(step, next);
        else if (step.containsKey("choose")) choose(step, next);
        else if (step.containsKey("turn")) turn(step, next);
        else compare(step, next);
    }

    private void place(Map<?, ?> step, Runnable next) {
        int index = GuideBook.number(step, "die");
        int[] to = cell(GuideBook.list(step, "to"));
        boolean good = (Boolean) step.get("ok");
        StackPane die = dice.get(index);
        fly(die, to, false, () -> {
            placed[index] = to;
            CellState empty = cells[to[0]][to[1]];
            cells[to[0]][to[1]] = new CellState(shown(die), empty.value(), empty.color());
            showWindow();
            land(die);
            die.setVisible(false);
            Bounds corner = boundsOf(to);
            Node mark = verdict(good);
            mark.relocate(corner.getMaxX() - DRAWING * 0.6, corner.getMinY() - DRAWING * 0.35);
            above.getChildren().setAll(mark);
            after(READING, () -> {
                above.getChildren().clear();
                if (good) next.run();
                else takeBack(index, next);
            });
        });
    }

    private void takeBack(int index, Runnable next) {
        int[] from = placed[index];
        CellState full = cells[from[0]][from[1]];
        cells[from[0]][from[1]] = new CellState(null, full.value(), full.color());
        showWindow();
        StackPane die = dice.get(index);
        die.setVisible(true);
        fly(die, from, true, () -> {
            land(die);
            next.run();
        });
    }

    private void fly(StackPane die, int[] cell, boolean back, Runnable next) {
        Bounds to = boundsOf(cell);
        Bounds from = above.sceneToLocal(die.localToScene(die.getLayoutBounds()));
        Point2D way = new Point2D(to.getCenterX() - from.getCenterX(), to.getCenterY() - from.getCenterY());
        if (Platform.getPreferences().isReducedMotion()) {
            after(1, next);
            return;
        }
        TranslateTransition move = new TranslateTransition(Duration.millis(FLIGHT), die);
        move.setFromX(back ? way.getX() : 0);
        move.setFromY(back ? way.getY() : 0);
        move.setToX(back ? 0 : way.getX());
        move.setToY(back ? 0 : way.getY());
        move.setInterpolator(Interpolator.EASE_BOTH);
        die.setViewOrder(-1);
        start(new ParallelTransition(move), next);
    }

    private static void land(StackPane die) {
        die.setTranslateX(0);
        die.setTranslateY(0);
        die.setViewOrder(0);
    }

    private void turnOver(Map<?, ?> step, Runnable next) {
        StackPane die = dice.get(GuideBook.number(step, "use"));
        card.getStyleClass().setAll("card", "in-use");
        left -= GuideBook.number(step, "cost");
        tokens.setText(Texts.count(left, "segnalino", "segnalini"));
        Die old = shown(die);
        ScaleTransition half = new ScaleTransition(Duration.millis(300), die);
        half.setToY(0);
        start(half, () -> {
            DieView turned = new DieView(new Die(GuideBook.number(step, "value"), old.color()), DIE);
            die.getChildren().setAll(turned);
            ScaleTransition rest = new ScaleTransition(Duration.millis(300), die);
            rest.setToY(1);
            start(rest, () -> after(READING, next));
        });
    }

    private void score(Map<?, ?> step, Runnable next) {
        List<int[]> chosen = GuideBook.list(step, "cells").stream().map(place -> cell((List<?>) place)).toList();
        int points = ((Long) step.get("points")).intValue();
        sum += points;
        total.setText(Texts.count(sum, "punto", "punti"));
        gain.setText(Texts.signed(points));
        gain.setVisible(true);
        for (int row = 0; row < cells.length; row++) {
            for (int column = 0; column < cells[row].length; column++) {
                int[] place = {row, column};
                boolean isChosen = chosen.stream().anyMatch(one -> Arrays.equals(one, place));
                Clickable.fade(view.cell(row, column), !isChosen && !chosen.isEmpty());
                if (isChosen) view.cell(row, column).getStyleClass().add("source-cell");
            }
        }
        after(SCORE, () -> {
            view.cells().forEach(cell -> {
                Clickable.fade(cell, false);
                cell.getStyleClass().remove("source-cell");
            });
            next.run();
        });
    }

    private void choose(Map<?, ?> step, Runnable next) {
        List<Node> chosen = new ArrayList<>();
        if (step.get("choose") instanceof Long index) {
            chosen.add(dice.get(index.intValue()).getChildren().getFirst());
            for (Object place : GuideBook.list(step, "cells")) {
                int[] cell = cell((List<?>) place);
                chosen.add(view.cell(cell[0], cell[1]));
            }
        } else {
            dice.forEach(die -> chosen.add(die.getChildren().getFirst()));
        }
        chosen.forEach(node -> node.getStyleClass().add(SELECTABLE));
        after(SCORE, () -> {
            chosen.forEach(node -> node.getStyleClass().remove(SELECTABLE));
            next.run();
        });
    }

    private void turn(Map<?, ?> step, Runnable next) {
        turns.forEach(turn -> turn.getStyleClass().remove(NOW));
        VBox turn = turns.get(GuideBook.number(step, "turn"));
        turn.getStyleClass().add(NOW);
        ((StackPane) turn.getChildren().getLast()).getChildren().setAll(new DieView(GuideBook.die((String) step.get("gets")), DIE));
        after(READING, next);
    }

    private void compare(Map<?, ?> step, Runnable next) {
        int row = GuideBook.number(step, "row") + 1;
        int winner = GuideBook.number(step, "winner");
        for (Node cell : ranking.getChildren()) {
            cell.getStyleClass().remove(NOW);
            if (GridPane.getRowIndex(cell) == row) cell.getStyleClass().add(NOW);
            if (winner >= 0 && GridPane.getRowIndex(cell) == 0 && GridPane.getColumnIndex(cell) == winner + 1) {
                ((Label) ((StackPane) cell).getChildren().getFirst()).setGraphic(verdict(true));
            }
        }
        after(READING, next);
    }

    private static Die shown(StackPane die) {
        return ((DieView) die.getChildren().getFirst()).getDie();
    }

    private Bounds boundsOf(int[] cell) {
        Node node = view.cell(cell[0], cell[1]);
        return above.sceneToLocal(node.localToScene(node.getLayoutBounds()));
    }

    private static int[] cell(List<?> place) {
        return new int[]{((Long) place.getFirst()).intValue(), ((Long) place.getLast()).intValue()};
    }
}
