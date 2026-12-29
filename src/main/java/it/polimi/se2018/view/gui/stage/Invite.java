package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

/**
 * How to open the invitation for the other networks by hand, laid over the waiting room.
 */
public final class Invite extends StackPane {
    private static final double WIDTH = 400;

    private final Pane root;

    private Invite(Pane root, String title, Node... content) {
        this.root = root;
        getStyleClass().add("veil");
        Button close = Texts.button("Chiudi", this::close);
        close.setCancelButton(true);
        close.setDefaultButton(true);
        close.getStyleClass().add("primary");
        HBox buttons = new HBox(close);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        VBox box = new VBox(14, Texts.label(title, "title"));
        box.getChildren().addAll(content);
        box.getChildren().add(buttons);
        box.getStyleClass().add("form");
        box.setMaxSize(WIDTH, Region.USE_PREF_SIZE);
        getChildren().add(box);
    }

    /**
     * @param url page of this computer that lets the others in, just opened in the browser.
     */
    public static void fromAnotherNetwork(Pane root, String url) {
        open(new Invite(root, "Da un'altra rete",
                Texts.label("Nel browser si apre la pagina con l'invito da mandare. Lasciala aperta fino alla fine della partita."),
                Texts.label("Se la pagina non si apre, scrivi nel browser questo indirizzo:"),
                Texts.label(url, "strong")));
    }

    /**
     * Takes away the invitation, if it is still open: nobody else can enter.
     */
    public static void closeIn(Pane root) {
        root.getChildren().removeIf(Invite.class::isInstance);
    }

    private static void open(Invite invite) {
        if (invite.root.getChildren().stream().noneMatch(Invite.class::isInstance))
            invite.root.getChildren().add(invite);
    }

    private void close() {
        root.getChildren().remove(this);
    }
}
