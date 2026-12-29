package it.polimi.se2018.network.server;

import java.util.function.Predicate;

/**
 * The rules for the names of the players.
 *
 * @author Luca Genoni
 */
public final class Nicknames {
    public static final int MAX_LENGTH = 20;
    public static final String TAKEN = "Questo nome è già usato da un altro giocatore.";

    private Nicknames() {
    }

    /**
     * @param requested name written by the player, can be missing.
     * @param taken     tells if a name is already used.
     * @return the name without useless spaces, or a new one if it is missing.
     */
    public static String normalize(String requested, Predicate<String> taken) {
        if (requested != null && !requested.isBlank()) return requested.strip().replaceAll(" +", " ");
        int counter = 1;
        while (taken.test("Anon" + counter)) counter++;
        return "Anon" + counter;
    }

    /**
     * @return why the name can't be used, null if it is right.
     */
    public static String problemOf(String nickname) {
        if (nickname.length() > MAX_LENGTH) return "Il nome può avere al massimo " + MAX_LENGTH + " caratteri.";
        // a control character could change the terminal of the other players
        if (!nickname.codePoints().allMatch(Nicknames::isAllowed))
            return "Il nome può contenere solo lettere, numeri, spazi, punti e trattini.";
        return null;
    }

    private static boolean isAllowed(int character) {
        if (" ._-".indexOf(character) >= 0 || Character.isLetterOrDigit(character)) return true;
        int type = Character.getType(character);
        return type == Character.LETTER_NUMBER || type == Character.OTHER_NUMBER;
    }
}
