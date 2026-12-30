package it.polimi.se2018.network;

/**
 * A value of the configuration that can't be used. Its message is for who has written it.
 */
public class WrongSettingException extends IllegalArgumentException {

    WrongSettingException(String name, String value, String needed) {
        super(name + " vale «" + value + "»: " + needed + ".");
    }
}
