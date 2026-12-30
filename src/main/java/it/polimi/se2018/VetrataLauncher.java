package it.polimi.se2018;

import it.polimi.se2018.network.EventFilter;
import it.polimi.se2018.network.WrongSettingException;
import it.polimi.se2018.network.server.ServerConsole;
import it.polimi.se2018.view.cli.CliController;
import it.polimi.se2018.view.cli.CliParser;
import it.polimi.se2018.view.gui.GuiMain;

import java.util.NoSuchElementException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Entry point of the program. Without arguments it opens the window, from where a player can also host a game.
 */
public class VetrataLauncher {
    private static final Logger LOGGER = Logger.getLogger(VetrataLauncher.class.getName());
    private static final String USAGE = """
            Senza argomenti si apre la finestra del gioco. Altrimenti:
              server   avvia il server con indirizzo e porte predefiniti
              cli      gioca dal terminale
              menu     sceglie dal terminale che cosa avviare""";

    private VetrataLauncher() {
    }

    public static void main(String[] args) {
        EventFilter.protectProgram();
        try {
            switch (args.length == 0 ? "" : args[0]) {
                case "" -> openWindow();
                case "server" -> ServerConsole.start();
                case "cli" -> CliController.main(new String[0]);
                case "menu" -> choose();
                default -> System.out.println(USAGE);
            }
        } catch (WrongSettingException ex) {
            System.err.println("Impostazione sbagliata. " + ex.getMessage());
            System.exit(1);
        } catch (NoSuchElementException _) {
            System.out.println("\nInput terminato.");
        }
    }

    private static void openWindow() {
        try {
            GuiMain.launchGui();
        } catch (RuntimeException | LinkageError ex) {
            LOGGER.log(Level.FINE, "No window", ex);
            System.out.println("La finestra del gioco non può essere aperta su questo computer. Si può usare il terminale.");
            choose();
        }
    }

    private static void choose() {
        CliParser input = new CliParser();
        System.out.print("Digita 0 per avviare il server, 1 per il client: ");
        if (input.parseInt(1) == 0) {
            ServerConsole.ask();
            return;
        }
        System.out.print("Digita 0 per avviare la CLI, 1 per la GUI: ");
        if (input.parseInt(1) == 0) CliController.main(new String[0]);
        else openWindow();
    }
}
