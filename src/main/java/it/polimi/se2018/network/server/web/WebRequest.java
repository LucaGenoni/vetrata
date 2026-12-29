package it.polimi.se2018.network.server.web;

import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * The first part of an HTTP request. The body is never read.
 *
 * @param path    without what follows the question mark.
 * @param headers the names are in lower case.
 */
record WebRequest(String method, String path, Map<String, String> headers) {
    private static final int MAX_BYTES = 8192;

    /**
     * @throws IllegalArgumentException if it is not a request, or it is too long.
     */
    static WebRequest read(InputStream input) throws IOException {
        String[] lines = readHead(input).split("\r\n");
        String[] first = lines[0].split(" ");
        if (first.length != 3 || !first[1].startsWith("/") || !first[2].startsWith("HTTP/1."))
            throw new IllegalArgumentException("Not an HTTP request");
        Map<String, String> headers = new HashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon < 1) throw new IllegalArgumentException("Wrong header");
            String name = lines[i].substring(0, colon).toLowerCase(Locale.ROOT);
            String value = lines[i].substring(colon + 1).strip();
            // two hosts or two origins could be read in different ways
            if (headers.put(name, value) != null && (name.equals("host") || name.equals("origin")))
                throw new IllegalArgumentException("Repeated header");
        }
        return new WebRequest(first[0], first[1].replaceFirst("\\?.*", ""), headers);
    }

    private static String readHead(InputStream input) throws IOException {
        StringBuilder head = new StringBuilder();
        while (head.length() < MAX_BYTES) {
            int read = input.read();
            if (read < 0) throw new EOFException();
            head.append((char) read);
            if (read == '\n' && head.length() > 4 && head.substring(head.length() - 4).equals("\r\n\r\n"))
                return head.toString();
        }
        throw new IllegalArgumentException("Request too long");
    }

    String header(String name) {
        return headers.getOrDefault(name, "");
    }

}
