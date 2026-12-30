package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.OptionalInt;

/**
 * The waiting room, with the players already there.
 *
 * @author Luca Genoni
 */
public class WaitGame extends Form {

    private static final double GAP = 28;
    private static final double ROOM_WIDTH = 370;

    private final Label start = Texts.label("");
    private final VBox players = new VBox(4);
    private final InviteCard sameNetwork = new InviteCard("Sulla stessa Wi-Fi", "Inquadra il codice con il telefono.");
    private final InviteCard otherNetworks;
    private final HBox invites;
    private final Button startNow;
    private final Label decides = Texts.label("", "muted");

    public WaitGame(PlayerActions actions) {
        super("Sala d'attesa");
        otherNetworks = new InviteCard("Da un'altra rete", "Manda il link a chi non è qui.",
                Texts.button("Riprova", actions::prepareRemoteInvite),
                Texts.button("Apri nel browser", actions::inviteFromAnotherNetwork));
        invites = new HBox(GAP, sameNetwork, otherNetworks);
        startNow = Texts.button("Comincia la partita", actions::startNow);
        startNow.getStyleClass().add("primary");
        VBox room = new VBox(14, start,
                Texts.label("Giocatori collegati", "strong"), players, startNow, decides,
                new HBox(8, Texts.button("Come si gioca", actions::showGuide), Texts.button("Esci", actions::leaveGame)));
        room.setMinWidth(ROOM_WIDTH);
        room.setMaxWidth(ROOM_WIDTH);
        addAll(new HBox(GAP, room, invites));
        updateTime(OptionalInt.empty());
        hideInvites();
    }

    /**
     * The server is inside this program, so this player can invite the others.
     *
     * @param phoneUrl page for the phones of the same network, null if they can't reach it.
     */
    public void showInvites(String phoneUrl) {
        sameNetwork.update(new InviteState(phoneUrl, phoneUrl != null ? null
                : "Il telefono non può raggiungere questo computer. Collega il computer alla Wi-Fi e riapri il gioco."));
        show(invites, true);
        setBoxWidth(Region.USE_PREF_SIZE);
    }

    public final void hideInvites() {
        show(invites, false);
        setBoxWidth(WIDTH);
    }

    public void updateRemoteInvite(InviteState state) {
        otherNetworks.update(state);
    }

    /**
     * @param seconds time to the start of the game, nothing if there are not enough players.
     */
    public void updateTime(OptionalInt seconds) {
        start.setText(seconds.isEmpty() ? "Si gioca da 2 a 6: manca almeno un giocatore."
                : "La partita comincia fra " + Texts.count(seconds.getAsInt(), "secondo", "secondi") + ".");
    }

    /**
     * @param nickname name of this player, in the list even if the server has not sent it yet.
     */
    public void update(String nickname, List<String> others) {
        players.getChildren().setAll(Texts.label(nickname + " (tu)"));
        others.stream().filter(name -> !name.equals(nickname))
                .forEach(name -> players.getChildren().add(Texts.label(name)));
        boolean enough = others.size() > 1;
        boolean first = enough && others.getFirst().equals(nickname);
        show(startNow, first);
        show(decides, enough && !first);
        if (enough) decides.setText(others.getFirst() + " può cominciare prima.");
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
