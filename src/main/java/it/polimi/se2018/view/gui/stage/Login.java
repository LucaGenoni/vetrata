package it.polimi.se2018.view.gui.stage;

import it.polimi.se2018.view.gui.PlayerActions;
import it.polimi.se2018.view.gui.gamestage.Texts;
import javafx.scene.control.Button;
import javafx.scene.control.TextField;
import javafx.scene.control.TextFormatter;
import javafx.scene.layout.HBox;

/**
 * The screen for the choice of the nickname.
 *
 * @author Luca Genoni
 */
public class Login extends Form {

    /**
     * The server refuses longer names.
     */
    private static final int LONGEST_NAME = 20;

    private final PlayerActions actions;
    private final TextField nickname = new TextField();
    private final Button enter = Texts.button("Entra", this::login);

    public Login(PlayerActions actions) {
        super("Scegli un nome");
        this.actions = actions;
        nickname.setPromptText("Lascialo vuoto per un nome casuale");
        nickname.setTextFormatter(new TextFormatter<String>(
                change -> change.getControlNewText().length() <= LONGEST_NAME ? change : null));
        enter.setDefaultButton(true);
        enter.getStyleClass().add("primary");
        addAll(field("Nome", nickname), new HBox(8, enter, Texts.button("Indietro", actions::disconnect)));
    }

    /**
     * Lets the player write a name, or another one if the server refused the last.
     *
     * @param error why the server refused the name, empty at the first attempt.
     */
    public void open(String error) {
        enter.setDisable(false);
        showMessage(error, true);
    }

    private void login() {
        enter.setDisable(true);
        showMessage("Accesso in corso.", false);
        actions.login(nickname.getText().strip());
    }
}
