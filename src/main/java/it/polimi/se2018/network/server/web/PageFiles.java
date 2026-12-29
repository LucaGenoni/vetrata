package it.polimi.se2018.network.server.web;

import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * The files of the web page, that are inside the program in the folder "web".
 */
final class PageFiles {
    private static final Map<String, String> TYPES = Map.ofEntries(
            Map.entry("html", "text/html; charset=utf-8"),
            Map.entry("css", "text/css; charset=utf-8"),
            Map.entry("js", "text/javascript; charset=utf-8"),
            Map.entry("mjs", "text/javascript; charset=utf-8"),
            Map.entry("json", "application/json; charset=utf-8"),
            Map.entry("webmanifest", "application/manifest+json; charset=utf-8"),
            Map.entry("wasm", "application/wasm"),
            Map.entry("woff2", "font/woff2"),
            Map.entry("svg", "image/svg+xml"),
            Map.entry("png", "image/png"),
            Map.entry("ico", "image/x-icon"));
    // no name starts with a dot, so there is no way to go up
    private static final Pattern PATH = Pattern.compile("(/[\\w-]+)*/[\\w-]+(\\.[\\w-]+)*\\.(?<extension>[a-z0-9]+)");

    private PageFiles() {
    }

    static WebResponse get(String path) throws IOException {
        String file = path.equals("/") ? "/index.html" : path;
        var matcher = PATH.matcher(file);
        String type = matcher.matches() ? TYPES.get(matcher.group("extension")) : null;
        if (type != null) {
            try (InputStream content = PageFiles.class.getResourceAsStream("/web" + file)) {
                if (content != null) return new WebResponse("200 OK", type, content.readAllBytes());
            }
        }
        return WebResponse.text("404 Not Found", "Questa pagina non esiste.");
    }
}
