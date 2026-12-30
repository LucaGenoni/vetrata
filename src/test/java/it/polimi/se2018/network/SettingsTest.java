package it.polimi.se2018.network;

import it.polimi.se2018.model.GameRules;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.utils.Resources;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SettingsTest {

    @Test
    void theEnvironmentChangesTheFiles() {
        Properties room = Settings.change(Resources.properties(RoomSettings.FILE),
                Map.of("VETRATA_TURN_TIMEOUT", " 45 ", "VETRATA_ROOM_TIMEOUT", "")::get);
        assertEquals(Duration.ofSeconds(45), RoomSettings.of(room).game().turn());
        assertEquals(RoomSettings.load().toStart(), RoomSettings.of(room).toStart());
        assertEquals("VETRATA_WEB_PORT", Settings.variable("WEB_PORT"));
    }

    @Test
    void withoutAnAddressTheServerFindsItsOwn() {
        assertEquals("10.0.0.7", new ConnectionSettings("localhost", "10.0.0.7", 0, 0, 0, 0).ownAddress());
        assertEquals(LocalNetwork.address().getHostAddress(), new ConnectionSettings("localhost", "", 0, 0, 0, 0).ownAddress());
    }

    @Test
    void thePageHasTheSamePlayers() throws IOException {
        try (InputStream page = Resources.open("web/app.mjs")) {
            assertTrue(new String(page.readAllBytes(), StandardCharsets.UTF_8).contains("const SEATS = " + GameRules.MAX_PLAYERS + ";"));
        }
    }
}
