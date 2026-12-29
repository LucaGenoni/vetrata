package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.utils.QrCode;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/**
 * How the others can enter with a phone, laid over the waiting room.
 */
public final class Invite extends StackPane {
    private static final double WIDTH = 400;
    private static final int SQUARE = 7;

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
     * @param url page for the phones of the same network, null if there is none.
     */
    public static void withPhone(Pane root, String url) {
        if (url == null) {
            open(new Invite(root, "Invita con il telefono", Texts.label(
                    "Il telefono non può raggiungere questo computer. Collega il computer alla Wi-Fi e riapri il gioco.")));
            return;
        }
        open(new Invite(root, "Invita con il telefono",
                Texts.label("Collega il telefono alla stessa Wi-Fi e inquadra il codice."),
                new HBox(picture(new QrCode(url))), Texts.label(url, "strong")));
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

    private static Node picture(QrCode code) {
        StringBuilder squares = new StringBuilder();
        for (int y = 0; y < code.getSize(); y++)
            for (int x = 0; x < code.getSize(); x++)
                if (code.isDark(x, y))
                    squares.append("M%d %dh%dv%dh-%dz".formatted(x * SQUARE, y * SQUARE, SQUARE, SQUARE, SQUARE));
        SVGPath path = new SVGPath();
        path.setContent(squares.toString());
        path.setSmooth(false);
        StackPane picture = new StackPane(path);
        picture.getStyleClass().add("qr");
        double side = (code.getSize() + 2.0 * QrCode.MARGIN) * SQUARE;
        picture.setMinSize(side, side);
        picture.setMaxSize(side, side);
        picture.setAccessibleText("Codice QR dell'indirizzo");
        return picture;
    }
}
