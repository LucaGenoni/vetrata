package it.polimi.se2018.web;

import java.util.List;
import java.util.Map;

/**
 * Writes maps, lists, texts, numbers and booleans in JSON. The view is written at every change on the phone of a player:
 * here each part is written once, while json-simple copies it again at every level.
 */
public final class JsonWriter {
    private final StringBuilder json = new StringBuilder(16_384);

    private JsonWriter() {
    }

    public static String write(Object value) {
        JsonWriter writer = new JsonWriter();
        writer.append(value);
        return writer.json.toString();
    }

    private void append(Object value) {
        switch (value) {
            case Map<?, ?> map -> appendMap(map);
            case List<?> list -> appendList(list);
            case String text -> appendText(text);
            case null, default -> json.append(value);
        }
    }

    private void appendMap(Map<?, ?> map) {
        char separator = '{';
        for (Map.Entry<?, ?> entry : map.entrySet()) {
            json.append(separator);
            append(entry.getKey());
            json.append(':');
            append(entry.getValue());
            separator = ',';
        }
        json.append(map.isEmpty() ? "{}" : "}");
    }

    private void appendList(List<?> list) {
        char separator = '[';
        for (Object value : list) {
            json.append(separator);
            append(value);
            separator = ',';
        }
        json.append(list.isEmpty() ? "[]" : "]");
    }

    private void appendText(String text) {
        json.append('"');
        for (int i = 0; i < text.length(); i++) {
            char character = text.charAt(i);
            if (character == '"' || character == '\\') json.append('\\').append(character);
            else if (character == '\n') json.append("\\n");
            else if (character < ' ') json.append(' ');
            else json.append(character);
        }
        json.append('"');
    }
}
