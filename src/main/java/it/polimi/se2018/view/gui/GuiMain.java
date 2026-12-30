package it.polimi.se2018.view.gui;

import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.network.Settings;
import it.polimi.se2018.network.client.ClientFactory;
import it.polimi.se2018.network.discovery.ServerFinder;
import it.polimi.se2018.network.server.LocalServer;
import it.polimi.se2018.network.server.room.RoomSettings;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.Region;
import javafx.stage.Stage;

import java.util.Objects;

/**
 * Main class for the Gui, where the JavaFx Application start.
 *
 * @author Luca Genoni
 */
public class GuiMain extends Application {

    private static final double MIN_WIDTH = 960;
    private static final double MIN_HEIGHT = 600;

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
        HostedServer hosted = new HostedServer(() -> LocalServer.start(ConnectionSettings.load(),
                RoomSettings.of(Settings.load(RoomSettings.FILE))),
                new RemoteInvite(new InstalledBrowser(), RemoteInvite::answers));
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
        stage.setMinWidth(MIN_WIDTH);
        stage.setMinHeight(MIN_HEIGHT);
        stage.setMaximized(true);
        stage.show();
    }

    static Scene createScene(Region content) {
        Scene scene = new Scene(new Zoom(content), Zoom.WIDTH, Zoom.HEIGHT);
        scene.getStylesheets().add(Objects.requireNonNull(GuiMain.class.getResource("/gui/style.css")).toExternalForm());
        return scene;
    }

    @Override
    public void stop() {
        controllerGUI.shutDown();
    }
}
