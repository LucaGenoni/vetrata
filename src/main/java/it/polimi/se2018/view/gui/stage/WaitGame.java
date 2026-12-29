package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.OptionalInt;

/**
 * The waiting room, with the players already there.
 *
 * @author Luca Genoni
 */
public class WaitGame extends Form {

    private final Label start = Texts.label("");
    private final VBox players = new VBox(4);
    private final HBox invites;
    private final Button startNow;
    private final Label decides = Texts.label("", "muted");

    public WaitGame(PlayerActions actions) {
        super("Sala d'attesa");
        invites = new HBox(8, Texts.button("Invita con il telefono", actions::inviteWithPhone),
                Texts.button("Da un'altra rete", actions::inviteFromAnotherNetwork));
        startNow = Texts.button("Comincia la partita", actions::startNow);
        startNow.getStyleClass().add("primary");
        addAll(start,
                Texts.label("Giocatori collegati", "strong"), players, startNow, decides, invites,
                new HBox(8, Texts.button("Come si gioca", actions::showGuide), Texts.button("Esci", actions::leaveGame)));
        updateTime(OptionalInt.empty());
        setHost(false);
    }

    /**
     * @param host true if the server is inside this program, so this player can invite the others.
     */
    public final void setHost(boolean host) {
        invites.setVisible(host);
        invites.setManaged(host);
    }

    /**
     * @param seconds time to the start of the game, nothing if there are not enough players.
     */
    public void updateTime(OptionalInt seconds) {
        start.setText(seconds.isEmpty() ? "Si gioca da 2 a 4: manca almeno un giocatore."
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
