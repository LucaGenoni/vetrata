package it.polimi.se2018.network.server.room;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.utils.Resources;

import java.time.Duration;
import java.util.Properties;

/**
 * @param maxPlayers players that make a room full.
 * @param toStart    time from the entrance of the last player to the start of the game.
 * @param game       times of the game.
 */
public record RoomSettings(int maxPlayers, Duration toStart, GameTimes game) {
    public static final int MIN_PLAYERS = 2;

    /**
     * The file of configuration has the times in seconds.
     */
    public static RoomSettings load() {
        Properties properties = Resources.properties("configurations/gameroom_configuration.properties");
        return new RoomSettings(
                Integer.parseInt(properties.getProperty("maxPlayer")),
                seconds(properties, "roomTimeout"),
                new GameTimes(seconds(properties, "turnTimeout"), seconds(properties, "comeBackTimeout")));
    }

    private static Duration seconds(Properties properties, String name) {
        return Duration.ofSeconds(Integer.parseInt(properties.getProperty(name)));
    }
}
