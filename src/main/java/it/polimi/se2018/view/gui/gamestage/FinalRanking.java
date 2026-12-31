package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.fair.Verdict;
import it.polimi.se2018.view.UIInterface;
import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.PlayerState;
import it.polimi.se2018.view.gui.state.Podium;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;

/**
 * The end of the game: a line for each player with all his points.
 */
public class FinalRanking extends VBox {

    private static final double POSITION_WIDTH = 20;
    private static final double NAME_WIDTH = 200;
    private static final double POINTS_WIDTH = 110;

    private final GameState state;
    private final Podium podium;

    /**
     * @param verdict   null until it is known, or for ever with a server that does not prove anything.
     * @param showBoard what to do to look at the windows again.
     */
    public FinalRanking(GameState state, Verdict verdict, PlayerActions actions, Runnable showBoard) {
        super(24);
        this.state = state;
        this.podium = state.getPodium();
        getStyleClass().add("screen");
        setAlignment(Pos.CENTER);
        HBox buttons = new HBox(8, Texts.button("Guarda il tavolo", showBoard),
                Texts.button("Torna all'inizio", actions::leaveGame));
        buttons.setAlignment(Pos.CENTER);
        getChildren().addAll(Texts.label(result(), "title"), table(),
                Texts.label(UIInterface.TIE_RULE, "muted"), verdictLine(verdict), buttons);
    }

    /**
     * It has its place also before the check is over, so the buttons do not move.
     */
    private static VBox verdictLine(Verdict verdict) {
        VBox line = new VBox(2, Texts.label(verdict == null ? " " : verdict.mark() + verdict.title(), "strong"), Texts.label(verdict == null ? " " : verdict.text()));
        line.getStyleClass().add("verdict-line");
        if (verdict != null) line.getStyleClass().add(verdict.result().name().toLowerCase(Locale.ROOT));
        line.setAlignment(Pos.CENTER);
        return line;
    }

    private String result() {
        for (int i = 0; i < podium.lines().size(); i++) {
            if (podium.lines().get(i).player() == state.getMe()) {
                return i == 0 ? "Hai vinto." : "Sei al posto numero " + (i + 1) + ".";
            }
        }
        return "La partita è finita.";
    }

    private GridPane table() {
        GridPane table = new GridPane();
        table.getStyleClass().addAll("card", "ranking");
        table.setMaxWidth(USE_PREF_SIZE);
        table.getColumnConstraints().addAll(new ColumnConstraints(POSITION_WIDTH), new ColumnConstraints(NAME_WIDTH));
        table.add(Texts.label("Giocatore", "muted"), 1, 0);
        for (int i = 0; i < podium.labels().size(); i++) {
            table.getColumnConstraints().add(new ColumnConstraints(POINTS_WIDTH));
            table.add(cell(podium.labels().get(i), "muted"), i + 2, 0);
        }
        for (int i = 0; i < podium.lines().size(); i++) addLine(table, i + 1, podium.lines().get(i));
        return table;
    }

    private void addLine(GridPane table, int position, Podium.Line line) {
        String style = line.player() == state.getMe() ? "strong" : "plain";
        List<PlayerState> players = state.getPlayers();
        String name = line.player() < players.size() ? players.get(line.player()).name() : "";
        table.add(Texts.label(Integer.toString(position), style), 0, position);
        VBox who = new VBox(Texts.label(name, style));
        if (line.player() < players.size() && players.get(line.player()).secret() != null)
            who.getChildren().add(Texts.label(players.get(line.player()).secret().name(), "muted"));
        table.add(who, 1, position);
        for (int i = 0; i < line.points().size(); i++) {
            // before the total there are the empty cells, that take points away
            int points = line.points().get(i);
            table.add(cell(i == line.points().size() - 2 ? Texts.signed(-points) : Integer.toString(points), style), i + 2, position);
        }
    }

    private static Label cell(String text, String style) {
        Label label = Texts.label(text, style, "number");
        label.setMaxWidth(Double.MAX_VALUE);
        GridPane.setHgrow(label, Priority.ALWAYS);
        return label;
    }
}
