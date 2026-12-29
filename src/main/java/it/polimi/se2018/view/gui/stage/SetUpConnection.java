package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.network.discovery.FoundServer;
import it.polimi.se2018.network.discovery.ServerSearch;
import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.RadioButton;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.OptionalInt;

/**
 * The first screen: hosting a game, the servers found in the network or, on request, the address of another one.
 *
 * @author Luca Genoni
 */
public class SetUpConnection extends Form {

    private static final int MAX_PORT = 65535;

    private final PlayerActions actions;
    private final TextField ip = new TextField();
    private final TextField port = new TextField();
    private final RadioButton socket = new RadioButton("Socket");
    private final Button host = Texts.button("Ospita una partita", this::host);
    private final VBox servers;
    private final VBox address;
    private final Button connect = Texts.button("Collegati", this::connect);
    private final Button toAddress = Texts.button("Inserisci l'indirizzo", () -> writeAddress(true));
    private final Button toServers = Texts.button("Torna all'elenco", () -> writeAddress(false));
    private final Button cancel;
    private boolean writing;
    private boolean connecting;

    public SetUpConnection(PlayerActions actions, ServerSearch search) {
        super("Vetrata");
        this.actions = actions;
        cancel = Texts.button("Annulla", actions::disconnect);
        ip.setPromptText("Ad esempio 192.168.1.20");
        port.setPromptText("Porta predefinita");
        connect.setDefaultButton(true);
        connect.getStyleClass().add("primary");

        RadioButton rmi = new RadioButton("RMI");
        ToggleGroup kind = new ToggleGroup();
        socket.setToggleGroup(kind);
        rmi.setToggleGroup(kind);
        socket.setSelected(true);

        host.getStyleClass().add("primary");
        servers = new VBox(8, host, Texts.label("Entra in una partita", "strong"),
                new ServerList(search, this::connect));
        VBox.setMargin(host, new Insets(0, 0, 10, 0));
        address = new VBox(14, field("Indirizzo del server", ip), field("Porta", port),
                field("Tipo di collegamento", new HBox(20, socket, rmi)));
        addAll(servers, address, new HBox(8, connect, toAddress, toServers, cancel,
                Texts.button("Come si gioca", actions::showGuide)));
        refresh();
    }

    /**
     * @param error why the last connection ended, empty if there is nothing to say.
     */
    public void open(String error) {
        setConnecting(false);
        showMessage(error, true);
    }

    private void writeAddress(boolean chosen) {
        writing = chosen;
        showMessage("", false);
        refresh();
        if (writing) ip.requestFocus();
    }

    private void host() {
        setConnecting(true);
        showMessage("Avvio della partita.", false);
        actions.hostGame();
    }

    private void connect() {
        OptionalInt number = parsePort(port.getText().strip());
        if (number.isEmpty()) {
            showMessage("La porta deve essere un numero fra 1 e " + MAX_PORT + ".", true);
            return;
        }
        connect(ip.getText().strip(), number.getAsInt(), socket.isSelected() ? 1 : 0);
    }

    private void connect(FoundServer server) {
        connect(server.host(), server.port(), server.protocol());
    }

    private void connect(String host, int portNumber, int rmi0socket1) {
        setConnecting(true);
        showMessage("Collegamento in corso.", false);
        actions.connect(host, portNumber, rmi0socket1);
    }

    private void setConnecting(boolean connecting) {
        this.connecting = connecting;
        refresh();
    }

    private void refresh() {
        show(servers, !writing);
        show(address, writing);
        show(connect, writing && !connecting);
        show(toAddress, !writing && !connecting);
        show(toServers, writing && !connecting);
        show(cancel, connecting);
        servers.setDisable(connecting);
        address.setDisable(connecting);
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /**
     * @return 0, the default port, if there is no text; nothing if the text is not a port.
     */
    static OptionalInt parsePort(String text) {
        if (text.isEmpty()) return OptionalInt.of(0);
        try {
            int number = Integer.parseInt(text);
            return number > 0 && number <= MAX_PORT ? OptionalInt.of(number) : OptionalInt.empty();
        } catch (NumberFormatException _) {
            return OptionalInt.empty();
        }
    }
}
