package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.network.discovery.FoundServer;
import it.polimi.se2018.network.discovery.ServerSearch;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.VBox;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * The servers of the local network. The search goes on in its own thread, only while the list is on the scene.
 */
class ServerList extends VBox {

    private static final long PAUSE_MILLIS = 1500;

    private final ServerSearch search;
    private final Consumer<FoundServer> choice;
    private final Label empty = Texts.label("Cerco i server nella rete.", "muted");
    private Thread searching;

    /**
     * @param choice what to do with the server chosen by the player.
     */
    ServerList(ServerSearch search, Consumer<FoundServer> choice) {
        super(8);
        this.search = search;
        this.choice = choice;
        getChildren().add(empty);
        sceneProperty().addListener((_, _, scene) -> {
            if (searching != null) searching.interrupt();
            searching = scene == null ? null : Thread.ofVirtual().name("Server search").start(this::keepSearching);
        });
    }

    private void keepSearching() {
        try {
            while (!Thread.currentThread().isInterrupted()) {
                List<FoundServer> found = search.find();
                Platform.runLater(() -> update(found));
                Thread.sleep(PAUSE_MILLIS);
            }
        } catch (InterruptedException _) {
            // the list left the scene
        }
    }

    /**
     * The rows already there are kept, so the keyboard focus stays where it is.
     */
    private void update(List<FoundServer> found) {
        if (found.isEmpty()) {
            empty.setText("Nessun server trovato. Il server deve essere acceso e nella stessa rete di questo computer.");
            getChildren().setAll(empty);
            return;
        }
        List<Node> rows = new ArrayList<>();
        for (FoundServer server : found) {
            ServerRow row = rowOf(server);
            row.update(server);
            rows.add(row);
        }
        if (!rows.equals(getChildren())) getChildren().setAll(rows);
    }

    private ServerRow rowOf(FoundServer server) {
        return getChildren().stream().filter(ServerRow.class::isInstance).map(ServerRow.class::cast)
                .filter(row -> row.isOf(server)).findFirst().orElseGet(() -> new ServerRow(server, choice));
    }
}
