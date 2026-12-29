package it.polimi.se2018.utils;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/**
 * Access to the files shipped inside the program, so that it runs from any folder.
 */
public final class Resources {

    private Resources() {
    }

    /**
     * @param path path of the file from the root of the resources, without the initial slash.
     * @return the content of the file, to be closed by the caller.
     */
    public static InputStream open(String path) {
        InputStream stream = Resources.class.getResourceAsStream("/" + path);
        if (stream == null) throw new IllegalArgumentException("Missing resource: " + path);
        return stream;
    }

    /**
     * @param path path of a .properties file.
     * @return the properties of the file.
     */
    public static Properties properties(String path) {
        Properties properties = new Properties();
        try (InputStream stream = open(path)) {
            properties.load(stream);
        } catch (IOException ex) {
            throw new UncheckedIOException(ex);
        }
        return properties;
    }
}
