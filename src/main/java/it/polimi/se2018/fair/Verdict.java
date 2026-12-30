package it.polimi.se2018.fair;

/**
 * Whether a game was played by the rules, as found out by playing it again.
 *
 * @param result what was found out.
 * @param code   few letters, the same for everybody only if everybody received the same game.
 * @param reason why it is not fair, or why it is not possible to say.
 */
public record Verdict(Result result, String code, String reason) {

    public enum Result {
        FAIR, WRONG, UNKNOWN
    }

    static Verdict fair(String code) {
        return new Verdict(Result.FAIR, code, "");
    }

    static Verdict wrong(String reason) {
        return new Verdict(Result.WRONG, "", reason);
    }

    static Verdict unknown(String reason) {
        return new Verdict(Result.UNKNOWN, "", reason);
    }

    /**
     * @return a tick or a cross, that the terminals may not have.
     */
    public String mark() {
        return switch (result) {
            case FAIR -> "\u2713 ";
            case WRONG -> "\u2717 ";
            case UNKNOWN -> "";
        };
    }

    public String title() {
        return switch (result) {
            case FAIR -> "Partita verificata";
            case WRONG -> "La partita non torna";
            case UNKNOWN -> "Partita non verificata";
        };
    }

    public String text() {
        return switch (result) {
            case FAIR -> "Dadi, mosse e punti sono giusti. Codice " + code + ": se è uguale per tutti, avete visto la stessa partita.";
            case WRONG -> reason + " Può essere una manomissione o un errore del gioco.";
            case UNKNOWN -> reason;
        };
    }
}
