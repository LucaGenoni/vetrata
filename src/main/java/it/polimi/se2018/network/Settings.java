package it.polimi.se2018.network;

import it.polimi.se2018.utils.Resources;

import java.util.Locale;
import java.util.Properties;
import java.util.function.UnaryOperator;

/**
 * The files of configuration inside the program, whose values can be changed from outside: turnTimeout with the
 * environment variable VETRATA_TURN_TIMEOUT, WEB_PORT with VETRATA_WEB_PORT.
 */
public final class Settings {
    private static final String PREFIX = "VETRATA_";

    private Settings() {
    }

    /**
     * @param path path of a .properties file.
     */
    public static Properties load(String path) {
        return change(Resources.properties(path), System::getenv);
    }

    /**
     * @param environment gives the value of a variable, null if it is missing.
     */
    static Properties change(Properties properties, UnaryOperator<String> environment) {
        for (String name : properties.stringPropertyNames()) {
            String value = environment.apply(variable(name));
            if (value != null && !value.isBlank()) properties.setProperty(name, value.strip());
        }
        return properties;
    }

    static String variable(String property) {
        return PREFIX + property.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
    }
}
