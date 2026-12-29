package it.polimi.se2018.view.cli;

import org.fusesource.jansi.AnsiConsole;

import java.io.PrintStream;
import java.util.concurrent.CancellationException;
import java.util.regex.Pattern;

/**
 * Reads the answers of the user, and asks again until they are valid.
 * Every method throws {@link java.util.NoSuchElementException} when the input is over
 * and {@link CancellationException} when the thread is interrupted while it waits.
 *
 * @author Matteo Formentin
 */
public class CliParser {
    private static final int MAX_PORT = 65535;
    private static final String BYTE = "(25[0-5]|2[0-4]\\d|1?\\d?\\d)";
    private static final Pattern ADDRESS = Pattern.compile("0?|(" + BYTE + "\\.){3}" + BYTE + "|[a-zA-Z][\\w.-]*");
    private static final Pattern NICKNAME = Pattern.compile("[\\p{L}\\p{N} ._-]{0,20}");

    private final InputLines lines;
    private final PrintStream out;

    public CliParser() {
        this(InputLines.standard(), AnsiConsole.out());
    }

    CliParser(InputLines lines, PrintStream out) {
        this.lines = lines;
        this.out = out;
    }

    /**
     * @return a number from 0 to upperBound.
     */
    public int parseInt(int upperBound) {
        return parseInRange(0, upperBound);
    }

    public int parsePort(int lowBound) {
        return parseInRange(lowBound, MAX_PORT);
    }

    int parseInRange(int min, int max) {
        while (true) {
            try {
                int number = Integer.parseInt(nextLine());
                if (number >= min && number <= max) return number;
            } catch (NumberFormatException ex) {
                // same answer as a number out of the range
            }
            String expected = min == max ? "" + min : "un numero da " + min + " a " + max;
            retry("Valore non valido. Inserisci " + expected + ": ");
        }
    }

    /**
     * @return the address of a host, "0" for the default one.
     */
    public String parseIp() {
        String address = parseMatching(ADDRESS, "Indirizzo non valido. Riprova: ");
        return address.isEmpty() ? "0" : address;
    }

    /**
     * @return the nickname, empty if the player leaves the choice to the server.
     */
    String parseNickname() {
        return parseMatching(NICKNAME, "Nome non valido: usa lettere, numeri, spazi, punti e trattini, al massimo 20. Riprova: ");
    }

    void waitEnter() {
        nextLine();
    }

    /**
     * Forgets what was typed before the question.
     */
    void discardTyped() {
        lines.discard();
    }

    private String parseMatching(Pattern valid, String error) {
        String line = nextLine();
        while (!valid.matcher(line).matches()) {
            retry(error);
            line = nextLine();
        }
        return line;
    }

    private String nextLine() {
        try {
            return lines.next().strip();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new CancellationException("The question is no longer valid");
        }
    }

    private void retry(String message) {
        out.print(CliMessage.error(message));
        out.flush();
    }
}
