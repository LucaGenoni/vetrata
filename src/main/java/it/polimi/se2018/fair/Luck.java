package it.polimi.se2018.fair;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.List;

/**
 * Nobody alone decides cards and dice: the server gives the fingerprint of a secret number, then every player adds a
 * number of his own, and the seed comes from all of them. The web page does the same in docs/fair.mjs.
 */
public final class Luck {
    private static final int BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private Luck() {
    }

    public static String newNumber() {
        byte[] bytes = new byte[BYTES];
        RANDOM.nextBytes(bytes);
        return HexFormat.of().formatHex(bytes);
    }

    public static boolean isNumber(Object value) {
        return value instanceof String text && text.matches("[0-9a-f]{64}");
    }

    static String commitTo(String secret) {
        return fingerprint("vetrata secret " + secret);
    }

    /**
     * @param numbers the one of each player, empty where there is none.
     */
    static String seed(String secret, List<String> numbers) {
        return fingerprint("vetrata seed " + secret + " " + String.join(" ", numbers));
    }

    static String fingerprint(String text) {
        return HexFormat.of().formatHex(digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    static byte[] digest(byte[] bytes) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(bytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
