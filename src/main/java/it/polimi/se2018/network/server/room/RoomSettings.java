package it.polimi.se2018.network.server.room;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.model.GameRules;
import it.polimi.se2018.network.Settings;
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
    private static final int LONGEST_TIME = 86_400; // seconds, a day
    public static final String FILE = "configurations/gameroom_configuration.properties";

    /**
     * The file of configuration has the times in seconds.
     */
    public static RoomSettings load() {
        return of(Resources.properties(FILE));
    }

    public static RoomSettings of(Properties properties) {
        return new RoomSettings(
                GameRules.MAX_PLAYERS,
                seconds(properties, "roomTimeout"),
                new GameTimes(seconds(properties, "turnTimeout"), seconds(properties, "comeBackTimeout")));
    }

    private static Duration seconds(Properties properties, String name) {
        return Duration.ofSeconds(Settings.number(properties, name, 1, LONGEST_TIME));
    }
}
