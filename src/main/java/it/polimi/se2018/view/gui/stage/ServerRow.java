package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.network.discovery.FoundServer;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.function.Consumer;

/**
 * A server of the list: one click to connect.
 */
class ServerRow extends Button {

    private static final double MARGINS = 26;

    private final Label name = Texts.label("", "strong");
    private final Label place = Texts.label("", "muted");
    private final Label waiting = new Label();
    private final HBox content;
    private FoundServer server;

    ServerRow(FoundServer server, Consumer<FoundServer> choice) {
        this.server = server;
        getStyleClass().add("server");
        setMaxWidth(Double.MAX_VALUE);
        setMinSize(0, Region.USE_PREF_SIZE);
        setOnAction(_ -> choice.accept(this.server));
        waiting.setMinWidth(Region.USE_PREF_SIZE);
        VBox texts = new VBox(2, name, place);
        HBox.setHgrow(texts, Priority.ALWAYS);
        content = new HBox(12, texts, waiting);
        content.setAlignment(Pos.CENTER_LEFT);
        content.prefWidthProperty().bind(widthProperty().subtract(MARGINS));
        setGraphic(content);
    }

    /**
     * As tall as the texts need, also when a long name goes on two lines.
     */
    @Override
    protected double computePrefHeight(double width) {
        double available = (width < 0 ? getWidth() : width) - MARGINS;
        return content.prefHeight(available) + snappedTopInset() + snappedBottomInset();
    }

    boolean isOf(FoundServer other) {
        return server.isSameServer(other);
    }

    void update(FoundServer newServer) {
        server = newServer;
        name.setText(server.name());
        place.setText((server.isThisComputer() ? "Questo computer" : server.host()) + ", porta " + server.port());
        waiting.setText(server.waitingPlayers() == 0 ? "Sala vuota" : server.waitingPlayers() + " in attesa");
        setAccessibleText(name.getText() + ", " + place.getText() + ", " + waiting.getText());
    }
}
