package it.polimi.se2018.view.gui;

import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.network.client.ClientFactory;
import it.polimi.se2018.network.discovery.ServerFinder;
import it.polimi.se2018.network.server.LocalServer;
import it.polimi.se2018.network.server.room.RoomSettings;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * Main class for the Gui, where the JavaFx Application start.
 *
 * @author Luca Genoni
 */
public class GuiMain extends Application {

    private static final double WIDTH = 1280;
    private static final double HEIGHT = 720;

    private ControllerGUI controllerGUI;

    /**
     * Starts the application and waits until the window is closed.
     */
    public static void launchGui() {
        launch();
    }

    @Override
    public void start(Stage stage) {
        ClientFactory factory = new ClientFactory();
        HostedServer hosted = new HostedServer(() -> LocalServer.start(ConnectionSettings.load(), RoomSettings.load()));
        controllerGUI = new ControllerGUI(factory::createClient, new ServerFinder(), hosted,
                getHostServices()::showDocument);
        stage.setTitle("Vetrata");
        Scene scene = createScene(controllerGUI.getRoot());
        scene.addEventHandler(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) controllerGUI.cancelMove();
        });
        stage.setScene(scene);
        stage.setOnCloseRequest(event -> {
            event.consume();
            controllerGUI.closeWindow(stage::close);
        });
        stage.show();
    }

    static Scene createScene(Parent root) {
        Scene scene = new Scene(root, WIDTH, HEIGHT);
        scene.getStylesheets().add(Objects.requireNonNull(GuiMain.class.getResource("/gui/style.css")).toExternalForm());
        return scene;
    }

    @Override
    public void stop() {
        controllerGUI.shutDown();
    }
}
