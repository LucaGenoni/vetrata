package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.utils.QrCode;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.SVGPath;

/**
 * A way to enter: its QR code, always in sight in the waiting room, and the link to send.
 */
class InviteCard extends VBox {
    private static final double SIDE = 250;

    private final Label help;
    private final Node[] whenMissing;
    private final StackPane place = new StackPane();
    private final FlowPane buttons = new FlowPane(8, 8);

    /**
     * @param whenMissing buttons to show if there is no link.
     */
    InviteCard(String title, String text, Node... whenMissing) {
        super(10);
        this.whenMissing = whenMissing;
        help = Texts.label(text);
        place.setMinSize(SIDE, SIDE);
        place.setMaxSize(SIDE, SIDE);
        buttons.setPrefWrapLength(SIDE);
        setMinWidth(SIDE);
        setMaxWidth(SIDE);
        getChildren().addAll(Texts.label(title, "strong"), place, help, buttons);
        update(InviteState.PREPARING);
    }

    void update(InviteState state) {
        buttons.getChildren().clear();
        help.setVisible(state.link() != null);
        help.setManaged(state.link() != null);
        if (state.link() != null) {
            place.getStyleClass().setAll("qr");
            place.getChildren().setAll(picture(new QrCode(state.link())));
            buttons.getChildren().setAll(copyButton(state.link()));
        } else {
            place.getStyleClass().setAll("no-qr");
            place.getChildren().setAll(Texts.label(state.problem() == null ? "Preparo il codice." : state.problem()));
            if (state.problem() != null) buttons.getChildren().setAll(whenMissing);
        }
    }

    private static Button copyButton(String link) {
        Button copy = Texts.button("Copia il link", () -> {
        });
        copy.setOnAction(_ -> {
            ClipboardContent content = new ClipboardContent();
            content.putString(link);
            Clipboard.getSystemClipboard().setContent(content);
            copy.setText("Link copiato");
        });
        return copy;
    }

    private static Node picture(QrCode code) {
        int square = (int) (SIDE / (code.getSize() + 2 * QrCode.MARGIN));
        StringBuilder squares = new StringBuilder();
        for (int y = 0; y < code.getSize(); y++)
            for (int x = 0; x < code.getSize(); x++)
                if (code.isDark(x, y))
                    squares.append("M%d %dh%dv%dh-%dz".formatted(x * square, y * square, square, square, square));
        SVGPath path = new SVGPath();
        path.setContent(squares.toString());
        path.setAccessibleText("Codice QR dell'invito");
        return path;
    }
}
