package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.UIInterface;
import it.polimi.se2018.view.gui.state.CellState;
import it.polimi.se2018.view.gui.state.Die;
import it.polimi.se2018.view.gui.state.WindowState;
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

import static it.polimi.se2018.model.dice.DiceColor.*;

/**
 * The rules of the game in a few pages, laid over the scene. The game goes on behind it.
 */
public class Guide extends StackPane {
    private static final double WIDTH = 520;
    private static final double PAGE_HEIGHT = 330;

    private final Pane root;
    private final List<Node> pages = List.of(goal(), firstDice(), neighbours(), turn(), points());
    private final StackPane page = new StackPane();
    private final Label number = Texts.label("", "muted");
    private final Button previous = Texts.button("Indietro", () -> show(-1));
    private final Button next = Texts.button("Avanti", () -> show(1));
    private int current;

    private Guide(Pane root) {
        this.root = root;
        getStyleClass().add("veil");
        page.setAlignment(Pos.TOP_LEFT);
        page.setMinHeight(PAGE_HEIGHT);
        next.getStyleClass().add("primary");
        next.setDefaultButton(true);
        Button close = Texts.button("Chiudi", this::close);
        close.setCancelButton(true);
        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        HBox buttons = new HBox(8, number, space, close, previous, next);
        buttons.setAlignment(Pos.CENTER_LEFT);
        VBox box = new VBox(16, page, buttons);
        box.getStyleClass().add("form");
        box.setMaxSize(WIDTH, Region.USE_PREF_SIZE);
        getChildren().add(box);
        show(0);
    }

    /**
     * Opens the guide, unless it is already open.
     */
    public static void open(Pane root) {
        if (root.getChildren().stream().noneMatch(Guide.class::isInstance)) root.getChildren().add(new Guide(root));
    }

    private void close() {
        root.getChildren().remove(this);
    }

    private void show(int step) {
        current += step;
        page.getChildren().setAll(pages.get(current));
        number.setText((current + 1) + " di " + pages.size());
        previous.setDisable(current == 0);
        next.setDisable(current == pages.size() - 1);
    }

    //------------------------------------------------------------------------------------------------------------------
    // PAGES
    //------------------------------------------------------------------------------------------------------------------

    private static VBox page(String title, String text, Node... content) {
        VBox page = new VBox(14, Texts.label(title, "title"), Texts.label(text));
        page.getChildren().addAll(content);
        return page;
    }

    private static Node goal() {
        List<List<CellState>> rows = emptyWindow();
        put(rows, 0, 0, new Die(5, BLUE));
        put(rows, 0, 1, new Die(2, RED));
        put(rows, 1, 0, new Die(3, YELLOW));
        put(rows, 1, 2, new Die(6, GREEN));
        put(rows, 2, 1, new Die(1, PURPLE));
        return page("Lo scopo", "Riempi la tua vetrata di dadi per raggiungere gli obiettivi. Dopo 10 round vince chi ha più punti.",
                example(rows, false));
    }

    private static Node firstDice() {
        List<List<CellState>> rows = emptyWindow();
        put(rows, 0, 1, new Die(4, BLUE));
        return page("Dove piazzare i dadi", "Il primo dado va sul bordo. Ogni altro dado deve toccarne uno già "
                + "piazzato, anche in diagonale: qui può andare in una delle caselle segnate.", example(rows, true));
    }

    private static Node neighbours() {
        return page("Colori e valori", "Una casella colorata accetta solo dadi di quel colore, una con i punti solo "
                        + "quel valore. Fianco a fianco non possono stare due dadi con lo stesso colore o lo stesso valore.",
                pair("Sì", new Die(4, BLUE), new Die(2, RED), "Colore e valore diversi"),
                pair("No", new Die(4, BLUE), new Die(2, BLUE), "Stesso colore"),
                pair("No", new Die(4, BLUE), new Die(4, RED), "Stesso valore"));
    }

    private static Node turn() {
        return page("Il tuo turno", """
                Puoi piazzare un dado della riserva, usare una carta strumento, fare tutte e due le cose o passare il turno.

                In ogni round giochi due volte: si va dal primo all'ultimo giocatore, poi si torna indietro. Chi è \
                ultimo gioca quindi due turni di fila.

                Le carte strumento cambiano o spostano i dadi. Puoi usarne una per turno: costa 1 segnalino a chi \
                la usa per primo, poi 2.

                Quello che puoi giocare ha il bordo dorato. Finché non passi il turno puoi tornare indietro, tranne \
                quando un dado è già stato rilanciato o pescato.

                Se il tempo finisce, il turno passa. Chiunque può mettere in pausa la partita, al massimo per 5 \
                minuti.""");
    }

    private static Node points() {
        return page("I punti", "Alla fine si sommano:",
                line("Obiettivi pubblici", "sono uguali per tutti e danno punti ogni volta che li raggiungi. Se ne scegli uno, la vetrata mostra i dadi che contano"),
                line("Obiettivo segreto", "sommi i valori dei tuoi dadi di un colore, che gli altri non conoscono"),
                line("Segnalini rimasti", "1 punto ciascuno"),
                line("Caselle vuote", "1 punto in meno ciascuna"),
                Texts.label("Durante la partita vedi già i punti e la posizione di tutti, senza contare gli obiettivi segreti."),
                Texts.label(UIInterface.TIE_RULE));
    }

    //------------------------------------------------------------------------------------------------------------------
    // EXAMPLES
    //------------------------------------------------------------------------------------------------------------------

    private static VBox line(String name, String text) {
        return new VBox(2, Texts.label(name, "strong"), Texts.label(text));
    }

    private static HBox pair(String answer, Die left, Die right, String reason) {
        Label sign = Texts.badge(answer, answer.equals("No") ? "offline" : "turn");
        HBox dice = new HBox(3, new DieView(left, WindowView.MEDIUM), new DieView(right, WindowView.MEDIUM));
        HBox row = new HBox(14, dice, sign, Texts.label(reason));
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private static List<List<CellState>> emptyWindow() {
        List<List<CellState>> rows = new ArrayList<>();
        for (int row = 0; row < 4; row++) {
            List<CellState> cells = new ArrayList<>();
            for (int column = 0; column < 5; column++) cells.add(new CellState(null, 0, null));
            rows.add(cells);
        }
        return rows;
    }

    private static void put(List<List<CellState>> rows, int row, int column, Die die) {
        rows.get(row).set(column, new CellState(die, 0, null));
    }

    /**
     * @param markFree true to mark the cells next to the only die of the window.
     */
    private static Node example(List<List<CellState>> rows, boolean markFree) {
        WindowView view = new WindowView(WindowView.MEDIUM).withoutHeader();
        view.update(new WindowState("", 0, rows), (_, _) -> false);
        if (markFree) for (int index : new int[]{0, 2, 5, 6, 7}) view.mark(index);
        return view;
    }
}
