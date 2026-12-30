package it.polimi.se2018.view.gui;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.exception.network_exception.server.ServerStartException;
import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.network.client.ClientFactory;
import it.polimi.se2018.network.discovery.ServerSearch;
import it.polimi.se2018.network.server.LocalServer;
import it.polimi.se2018.network.server.room.RoomSettings;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Labeled;
import javafx.scene.control.TextField;
import javafx.scene.image.ImageView;
import javafx.scene.image.PixelReader;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Region;
import javafx.scene.text.Text;
import javafx.stage.Stage;

import javax.imageio.ImageIO;
import java.util.ArrayList;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Uses a {@link ControllerGUI} as a player would, without a screen.
 */
class GuiDriver {

    private static final List<Stage> STAGES = new ArrayList<>(); // of the JavaFX thread
    private static Boolean canDraw;

    private static final long PATIENCE = TimeUnit.SECONDS.toMillis(10);

    private Scene scene;
    private final ControllerGUI gui;

    GuiDriver(MemoryServer server) {
        this(server::createClient, List::of);
    }

    GuiDriver(ServerConnection.ClientMaker clientMaker, ServerSearch search) {
        this(clientMaker, search, new HostedServer(() -> {
            throw new ServerStartException(null);
        }, noInvite()), _ -> {
        });
    }

    GuiDriver(ServerConnection.ClientMaker clientMaker, ServerSearch search, HostedServer hosted,
              Consumer<String> browser) {
        gui = onFx(() -> new ControllerGUI(clientMaker, search, hosted, browser));
        scene = onFx(() -> {
            Stage stage = new Stage();
            stage.setScene(GuiMain.createScene(gui.getRoot()));
            stage.show();
            STAGES.add(stage);
            return stage.getScene();
        });
    }

    /**
     * @return false if the machine lacks what JavaFX needs to draw texts, on Linux the library Pango.
     */
    static synchronized boolean startToolkit() {
        if (canDraw == null) canDraw = tryToStart();
        return canDraw;
    }

    private static boolean tryToStart() {
        System.setProperty("glass.platform", "Headless");
        System.setProperty("prism.order", "sw");
        CompletableFuture<Void> started = new CompletableFuture<>();
        try {
            Platform.startup(() -> started.complete(null));
            started.join();
            Platform.setImplicitExit(false); // the next test opens other windows
            return onFx(() -> new Text("a").getLayoutBounds().getWidth() > 0);
        } catch (CompletionException _) {
            return false;
        }
    }

    static <T> T onFx(Supplier<T> action) {
        return CompletableFuture.supplyAsync(action, Platform::runLater).orTimeout(PATIENCE, TimeUnit.MILLISECONDS).join();
    }

    /**
     * A window left open keeps its memory until the last test.
     */
    static void closeAll() {
        onFx(() -> {
            STAGES.forEach(Stage::close);
            STAGES.clear();
            return null;
        });
    }

    /**
     * Asks to close the window, as with the button of the system.
     */
    void close(Runnable close) {
        onFx(() -> {
            gui.closeWindow(close);
            return null;
        });
    }

    /**
     * A window that can also host a game, with a true server on free ports.
     */
    static GuiDriver ofHost(HostedServer hosted, Consumer<String> browser) {
        return new GuiDriver(new ClientFactory()::createClient, List::of, hosted, browser);
    }

    static HostedServer newHostedServer(Duration toStart) {
        return newHostedServer(toStart, noInvite());
    }

    private static RemoteInvite noInvite() {
        return new RemoteInvite(_ -> {
            throw new IOException("No browser in the tests");
        }, _ -> false);
    }

    static HostedServer newHostedServer(Duration toStart, RemoteInvite remote) {
        ConnectionSettings anyPort = new ConnectionSettings("localhost", "", 0, 0, 0, 0, 50);
        RoomSettings rooms = new RoomSettings(6, toStart, new GameTimes(Duration.ofHours(1), Duration.ofHours(1)));
        return new HostedServer(() -> LocalServer.start(anyPort, rooms), remote);
    }

    void stop() {
        onFx(() -> {
            gui.shutDown();
            return null;
        });
    }

    void login(String nickname) {
        if (hasButton("Inserisci l'indirizzo")) press("Inserisci l'indirizzo");
        press("Collegati");
        await(() -> hasButton("Entra"));
        write(nickname);
        press("Entra");
    }

    void write(String text) {
        onFx(() -> {
            nodes(TextField.class).findFirst().orElseThrow().setText(text);
            return null;
        });
    }

    void press(String button) {
        await(() -> hasButton(button));
        onFx(() -> {
            nodes(Button.class).filter(node -> node.getText().equals(button)).findFirst().orElseThrow().fire();
            return null;
        });
    }

    void chooseServer(int index) {
        await(() -> count(".server") > index);
        onFx(() -> {
            selected(".server").skip(index).map(Button.class::cast).findFirst().orElseThrow().fire();
            return null;
        });
    }

    boolean hasButton(String text) {
        return onFx(() -> nodes(Button.class).anyMatch(node -> node.getText().equals(text) && !node.isDisabled()));
    }

    boolean shows(String text) {
        return onFx(() -> nodes(Labeled.class).anyMatch(node -> node.getText().contains(text)));
    }

    /**
     * @param selector which nodes to count among the visible ones, for example ".cell.selectable".
     */
    int count(String selector) {
        return onFx(() -> (int) selected(selector).count());
    }

    void click(String selector, int index) {
        await(() -> count(selector) > index);
        onFx(() -> {
            selected(selector).skip(index).findFirst().orElseThrow().getOnMouseClicked().handle(null);
            return null;
        });
    }

    /**
     * Clicks a button or another node, if it is still there.
     */
    void use(String selector, int index) {
        onFx(() -> {
            selected(selector).skip(index).findFirst().ifPresent(node -> {
                if (node instanceof Button button) button.fire();
                else if (node.getOnMouseClicked() != null) node.getOnMouseClicked().handle(null);
            });
            return null;
        });
    }

    String prompt() {
        return onFx(() -> selected(".prompt").map(node -> ((Labeled) node).getText()).toList().toString());
    }

    /**
     * @return the round written on the screen.
     */
    int round() {
        return onFx(() -> nodes(Labeled.class).map(Labeled::getText).filter(text -> text.matches("Round \\d+ di \\d+"))
                .map(text -> Integer.parseInt(text.split(" ")[1])).findFirst().orElse(0));
    }

    /**
     * Uses the card with this name, that must be on the table.
     */
    void useToolCard(String name) {
        await(() -> count(".card.selectable") > 0);
        onFx(() -> {
            selected(".card.selectable").filter(card -> hasText(card, name)).findFirst().orElseThrow()
                    .getOnMouseClicked().handle(null);
            return null;
        });
    }

    private static boolean hasText(Node node, String text) {
        return all(node).anyMatch(child -> child instanceof Labeled label && label.getText().equals(text));
    }

    void awaitText(String text) {
        await(() -> shows(text), "text: " + text);
    }

    static void await(BooleanSupplier condition) {
        await(condition, "condition");
    }

    private static void await(BooleanSupplier condition, String what) {
        long end = System.currentTimeMillis() + PATIENCE;
        while (!condition.getAsBoolean()) {
            if (System.currentTimeMillis() > end) throw new AssertionError("Not reached, " + what);
            Thread.onSpinWait();
        }
    }

    /**
     * @return the texts that do not fit where they are: cut by an ellipsis or out of the scene.
     */
    List<String> brokenTexts() {
        return onFx(() -> nodes(Labeled.class).filter(node -> !node.getText().isEmpty())
                .filter(node -> isCut(node) || isOutside(node))
                .map(Labeled::getText).toList());
    }

    /**
     * @return the texts that are too similar to what is behind them.
     */
    List<String> paleTexts() {
        return onFx(() -> Contrast.tooLow(scene.getRoot()));
    }

    private static boolean isCut(Labeled node) {
        return !(node.lookup(".text") instanceof Text text) || !text.getText().equals(node.getText());
    }

    private boolean isOutside(Node node) {
        return !scene.getRoot().localToScene(scene.getRoot().getLayoutBounds()).contains(node.localToScene(node.getLayoutBounds()));
    }

    /**
     * @return where the nodes are and how large, to see if something moves.
     */
    List<String> places(String selector) {
        return onFx(() -> selected(selector).map(node -> node.localToScene(node.getLayoutBounds()))
                .map(box -> "%.1f %.1f %.1f %.1f".formatted(box.getMinX(), box.getMinY(), box.getWidth(), box.getHeight())).toList());
    }

    /**
     * Moves the game in a scene of this size, without a window: the ones of the headless toolkit change size only once.
     */
    void resize(double width, double height) {
        onFx(() -> {
            Region root = (Region) scene.getRoot();
            scene.setRoot(new Region());
            List<String> styles = List.copyOf(scene.getStylesheets());
            scene = new Scene(root, width, height);
            scene.getStylesheets().setAll(styles);
            root.resize(width, height);
            return null;
        });
    }

    double getZoom() {
        return onFx(() -> {
            layout();
            return ((Zoom) scene.getRoot()).getZoom();
        });
    }

    /**
     * @return how many images are drawn: the scene must not need any.
     */
    long countImages() {
        return onFx(() -> nodes(ImageView.class).count());
    }

    void savePicture(Path folder, String name) {
        WritableImage image = onFx(() -> {
            layout();
            return scene.getRoot().snapshot(null, null);
        });
        BufferedImage picture = new BufferedImage((int) image.getWidth(), (int) image.getHeight(), BufferedImage.TYPE_INT_RGB);
        PixelReader pixels = image.getPixelReader();
        for (int y = 0; y < picture.getHeight(); y++) {
            for (int x = 0; x < picture.getWidth(); x++) picture.setRGB(x, y, pixels.getArgb(x, y));
        }
        try {
            Files.createDirectories(folder);
            ImageIO.write(picture, "png", folder.resolve(name + ".png").toFile());
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /**
     * Shows the last changes without waiting for the next frame.
     */
    private void layout() {
        scene.getRoot().applyCss();
        scene.getRoot().layout();
        scene.getRoot().layout();
    }

    private Stream<Node> selected(String selector) {
        layout();
        Set<Node> matching = scene.getRoot().lookupAll(selector);
        return all(scene.getRoot()).filter(matching::contains);
    }

    private <T extends Node> Stream<T> nodes(Class<T> type) {
        layout();
        return all(scene.getRoot()).filter(type::isInstance).map(type::cast);
    }

    private static Stream<Node> all(Node node) {
        if (!node.isVisible()) return Stream.empty();
        Stream<Node> self = Stream.of(node);
        if (!(node instanceof Parent parent)) return self;
        return Stream.concat(self, parent.getChildrenUnmodifiable().stream().flatMap(GuiDriver::all));
    }
}
