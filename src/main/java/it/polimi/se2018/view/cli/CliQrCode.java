package it.polimi.se2018.view.cli;

import it.polimi.se2018.utils.QrCode;
import org.fusesource.jansi.AnsiConsole;
import org.fusesource.jansi.AnsiType;

/**
 * Draws a QR code with characters: each one is two squares, one over the other.
 */
public final class CliQrCode {
    private static final String BLACK_ON_WHITE = "\u001b[38;5;16;48;5;231m";
    private static final String RESET = "\u001b[0m";
    // indexed by the dark squares: 1 for the upper one, 2 for the lower one
    private static final String SQUARES = " ▀▄█";

    private CliQrCode() {
    }

    /**
     * Prints nothing if the output is a file, or if it does not have the characters.
     */
    public static void print(String text) {
        boolean terminal = AnsiConsole.out().getType() != AnsiType.Redirected;
        if (!terminal || !System.out.charset().newEncoder().canEncode(SQUARES)) return;
        for (String row : draw(new QrCode(text)).split("\n")) {
            AnsiConsole.out().println("  " + BLACK_ON_WHITE + row + RESET);
        }
        AnsiConsole.out().flush();
    }

    /**
     * @return the rows of the code, with the light margin that the cameras need.
     */
    static String draw(QrCode code) {
        StringBuilder rows = new StringBuilder();
        int end = code.getSize() + QrCode.MARGIN;
        for (int y = -QrCode.MARGIN; y < end; y += 2) {
            for (int x = -QrCode.MARGIN; x < end; x++)
                rows.append(SQUARES.charAt((code.isDark(x, y) ? 1 : 0) + (code.isDark(x, y + 1) ? 2 : 0)));
            rows.append('\n');
        }
        return rows.toString();
    }
}
