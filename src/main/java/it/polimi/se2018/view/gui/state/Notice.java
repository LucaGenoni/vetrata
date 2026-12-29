package it.polimi.se2018.view.gui.state;

/**
 * The last thing the player has been told.
 */
public record Notice(String text, Kind kind) {

    public enum Kind {
        INFO,
        ERROR,
        /**
         * Still worth reading when the turn passes to someone else.
         */
        WARNING
    }

    static final Notice NOTHING = new Notice("", Kind.INFO);

    /**
     * @param text     message of the server, which may be missing.
     * @param fallback what to say in that case.
     */
    static Notice of(String text, String fallback, Kind kind) {
        String message = text == null || text.isBlank() ? fallback : text.strip();
        return new Notice(Character.toUpperCase(message.charAt(0)) + message.substring(1), kind);
    }
}
