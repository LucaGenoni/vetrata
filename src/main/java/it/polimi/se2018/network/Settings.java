package it.polimi.se2018.network;

import it.polimi.se2018.utils.Resources;

import java.util.Locale;
import java.util.Properties;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;

/**
 * The files of configuration inside the program, whose values can be changed from outside: turnTimeout with the
 * environment variable VETRATA_TURN_TIMEOUT, WEB_PORT with VETRATA_WEB_PORT.
 */
public final class Settings {
    private static final String PREFIX = "VETRATA_";
    private static final Pattern HOST = Pattern.compile("[A-Za-z0-9][A-Za-z0-9.-]{0,252}");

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

    /**
     * @throws WrongSettingException with the name of the variable, if the value is not a number between the two.
     */
    public static int number(Properties properties, String name, int min, int max) {
        String value = properties.getProperty(name);
        try {
            int number = Integer.parseInt(value);
            if (number >= min && number <= max) return number;
        } catch (NumberFormatException _) {
            // the same message as for a number out of the limits
        }
        throw new WrongSettingException(variable(name), value, "serve un numero intero da " + min + " a " + max);
    }

    /**
     * @return a name or an address, or an empty text.
     */
    static String host(Properties properties, String name) {
        String value = properties.getProperty(name);
        if (value.isEmpty() || HOST.matcher(value).matches()) return value;
        throw new WrongSettingException(variable(name), value, "serve solo l'indirizzo, per esempio 192.168.1.20");
    }

    static String variable(String property) {
        return PREFIX + property.replaceAll("([a-z])([A-Z])", "$1_$2").toUpperCase(Locale.ROOT);
    }
}
