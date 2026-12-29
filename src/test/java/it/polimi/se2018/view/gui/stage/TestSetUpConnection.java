package it.polimi.se2018.view.gui.stage;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.OptionalInt;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestSetUpConnection {

    @Test
    void acceptsPorts() {
        assertEquals(OptionalInt.of(0), SetUpConnection.parsePort(""));
        assertEquals(OptionalInt.of(1), SetUpConnection.parsePort("1"));
        assertEquals(OptionalInt.of(65535), SetUpConnection.parsePort("65535"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1", "65536", "abc", "99999999999"})
    void refusesWhatIsNotAPort(String text) {
        assertEquals(OptionalInt.empty(), SetUpConnection.parsePort(text));
    }
}
