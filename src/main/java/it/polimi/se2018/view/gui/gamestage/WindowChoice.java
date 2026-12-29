package it.polimi.se2018.view.gui.gamestage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.state.GameState;
import it.polimi.se2018.view.gui.state.Request;
import it.polimi.se2018.view.gui.state.WindowState;
import javafx.geometry.Pos;
import javafx.scene.layout.ColumnConstraints;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;

import java.util.List;

/**
 * The start of the game: the cards on the table and the windows to choose from.
 */
public class WindowChoice extends VBox {

    private final PlayerActions actions;
    private final StatusBar status;
    private final HBox windows = new HBox(16);
    private final GridPane tools = new GridPane(8, 0);
    private final GridPane objectives = new GridPane(8, 0);

    public WindowChoice(PlayerActions actions) {
        super(10);
        this.actions = actions;
        status = new StatusBar(actions);
        getStyleClass().add("screen");
        windows.setAlignment(Pos.CENTER);
        HBox.setHgrow(status, Priority.ALWAYS);
        HBox top = new HBox(12, status, Texts.button("Guida", actions::showGuide));
        top.setAlignment(Pos.CENTER);
        getChildren().addAll(top, windows, Texts.label("Obiettivi", "heading"), objectives,
                Texts.label("Carte strumento", "heading"), tools);
    }

    public void update(GameState state) {
        status.update(state);
        updateWindows(state);
        fill(tools, state.getToolCards().stream().map(CardView::toolCard).toList());
        fill(objectives, state.getObjectives().stream().map(CardView::objective).toList());
    }

    public void updateTime(GameState state) {
        status.updateTime(state);
    }

    /**
     * Puts the cards in a row, all with the same width.
     */
    private static void fill(GridPane row, List<CardView> cards) {
        row.getChildren().clear();
        row.getColumnConstraints().clear();
        for (int i = 0; i < cards.size(); i++) {
            ColumnConstraints column = new ColumnConstraints();
            column.setPercentWidth(100.0 / cards.size());
            row.getColumnConstraints().add(column);
            row.add(cards.get(i), i, 0);
        }
    }

    private void updateWindows(GameState state) {
        windows.getChildren().clear();
        List<WindowState> choices = state.getWindowChoices();
        for (int i = 0; i < choices.size(); i++) {
            int index = i;
            WindowView view = new WindowView(WindowView.MEDIUM);
            view.update(choices.get(i), (_, _) -> false);
            view.getStyleClass().add("card");
            if (isChosen(choices.get(i), state)) view.getStyleClass().add("chosen");
            Clickable.set(view, state.getRequest() == Request.WINDOW, () -> actions.chooseWindow(index));
            windows.getChildren().add(view);
        }
    }

    private static boolean isChosen(WindowState window, GameState state) {
        return state.me().window() != null && state.me().window().name().equals(window.name());
    }
}
