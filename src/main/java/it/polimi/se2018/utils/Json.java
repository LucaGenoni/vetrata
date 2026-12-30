package it.polimi.se2018.utils;

import java.io.IOException;
import java.io.Reader;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads JSON (RFC 8259): objects become maps with the same order, arrays become lists, whole numbers become Long and
 * the others Double. The text may come from anybody on the network, so it is strict and does not go too deep.
 */
public final class Json {
    private static final int MAX_DEPTH = 50;
    private static final int UNICODE_DIGITS = 4;
    private static final int HEXADECIMAL = 16;

    private final String text;
    private int at;

    /**
     * The text is not JSON.
     */
    public static class JsonException extends IllegalArgumentException {
        JsonException(String message) {
            super(message);
        }
    }

    private Json(String text) {
        this.text = text;
    }

    /**
     * @return a Map, a List, a String, a Long, a Double, a Boolean or null.
     * @throws JsonException if it is not JSON.
     */
    public static Object parse(String text) {
        Json json = new Json(text);
        Object value = json.value(0);
        json.skipSpaces();
        if (json.at < text.length()) throw json.wrong();
        return value;
    }

    public static Object parse(Reader reader) throws IOException {
        StringBuilder text = new StringBuilder();
        char[] part = new char[8192];
        for (int read = reader.read(part); read >= 0; read = reader.read(part)) text.append(part, 0, read);
        return parse(text.toString());
    }

    private JsonException wrong() {
        return new JsonException("Not JSON at character " + at);
    }

    private void skipSpaces() {
        while (at < text.length() && " \t\r\n".indexOf(text.charAt(at)) >= 0) at++;
    }

    private char next() {
        if (at >= text.length()) throw wrong();
        return text.charAt(at++);
    }

    /**
     * @return true if the next character, after the spaces, is this one. Then it is read.
     */
    private boolean skip(char expected) {
        skipSpaces();
        if (at >= text.length() || text.charAt(at) != expected) return false;
        at++;
        return true;
    }

    private void expect(char expected) {
        if (!skip(expected)) throw wrong();
    }

    private Object value(int depth) {
        if (depth > MAX_DEPTH) throw wrong();
        if (skip('{')) return object(depth);
        if (skip('[')) return array(depth);
        if (skip('"')) return string();
        if (word("true")) return true;
        if (word("false")) return false;
        if (word("null")) return null;
        return number();
    }

    private boolean word(String word) {
        if (!text.startsWith(word, at)) return false;
        at += word.length();
        return true;
    }

    private Map<String, Object> object(int depth) {
        Map<String, Object> object = new LinkedHashMap<>();
        if (skip('}')) return object;
        do {
            expect('"');
            String name = string();
            expect(':');
            object.put(name, value(depth + 1));
        } while (skip(','));
        expect('}');
        return object;
    }

    private List<Object> array(int depth) {
        List<Object> array = new ArrayList<>();
        if (skip(']')) return array;
        do array.add(value(depth + 1));
        while (skip(','));
        expect(']');
        return array;
    }

    /**
     * The first quote has already been read.
     */
    private String string() {
        StringBuilder string = new StringBuilder();
        for (char character = next(); character != '"'; character = next()) {
            if (character < ' ') throw wrong();
            string.append(character == '\\' ? escaped() : character);
        }
        return string.toString();
    }

    private char escaped() {
        char character = next();
        return switch (character) {
            case '"', '\\', '/' -> character;
            case 'b' -> '\b';
            case 'f' -> '\f';
            case 'n' -> '\n';
            case 'r' -> '\r';
            case 't' -> '\t';
            case 'u' -> unicode();
            default -> throw wrong();
        };
    }

    private char unicode() {
        int code = 0;
        for (int i = 0; i < UNICODE_DIGITS; i++) {
            int digit = "0123456789abcdef".indexOf(Character.toLowerCase(next()));
            if (digit < 0) throw wrong();
            code = code * HEXADECIMAL + digit;
        }
        return (char) code;
    }

    private Object number() {
        int start = at;
        if (at < text.length() && text.charAt(at) == '-') at++;
        int first = at;
        digits();
        if (text.charAt(first) == '0' && at > first + 1) throw wrong();
        boolean whole = true;
        if (at < text.length() && text.charAt(at) == '.') {
            whole = false;
            at++;
            digits();
        }
        if (at < text.length() && (text.charAt(at) == 'e' || text.charAt(at) == 'E')) {
            whole = false;
            at++;
            if (at < text.length() && (text.charAt(at) == '+' || text.charAt(at) == '-')) at++;
            digits();
        }
        String number = text.substring(start, at);
        try {
            if (whole) return Long.valueOf(number);
            return Double.valueOf(number);
        } catch (NumberFormatException _) {
            throw wrong(); // too long
        }
    }

    private void digits() {
        int start = at;
        while (at < text.length() && text.charAt(at) >= '0' && text.charAt(at) <= '9') at++;
        if (at == start) throw wrong();
    }
}
