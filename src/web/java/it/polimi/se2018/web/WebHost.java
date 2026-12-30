package it.polimi.se2018.web;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.network.server.room.RoomSettings;
import org.teavm.jso.JSExport;
import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

import java.time.Duration;

/**
 * What the page can call, through docs/game/host.mjs.
 */
public final class WebHost {

    @JSFunctor
    public interface ViewFunction extends JSObject {
        void show(int seat, String view);
    }

    /**
     * A room seen from JavaScript.
     */
    public interface PageRoom extends JSObject {
        /**
         * @return the number of the seat, or why the player can't enter.
         */
        String join(String name);

        void leave(int seat);

        /**
         * @param seed 32 bytes in hexadecimal, or empty for any game.
         */
        String start(String seed);

        /**
         * The solo mode, for a room with one player; null if it is started.
         */
        String startSolo(int difficulty, String seed);

        void action(int seat, String json);

        void down(int seat);

        void up(int seat);
    }

    private record ExportedRoom(WebRoom room) implements PageRoom {

        @Override
        public String join(String name) {
            try {
                return String.valueOf(room.join(name));
            } catch (IllegalArgumentException ex) {
                return ex.getMessage();
            }
        }

        @Override
        public void leave(int seat) {
            room.leave(seat);
        }

        @Override
        public String start(String seed) {
            return seed.isEmpty() ? room.start() : room.start(seed);
        }

        @Override
        public String startSolo(int difficulty, String seed) {
            return room.startSolo(difficulty, seed);
        }

        @Override
        public void action(int seat, String json) {
            room.action(seat, json);
        }

        @Override
        public void down(int seat) {
            room.down(seat);
        }

        @Override
        public void up(int seat) {
            room.up(seat);
        }
    }

    private WebHost() {
    }

    /**
     * @param turn     milliseconds for a turn, 0 for the times of the game.
     * @param comeBack milliseconds that the others wait for who is missing.
     */
    @JSExport
    public static PageRoom createRoom(Clock clock, ViewFunction onView, int turn, int comeBack) {
        RoomSettings settings = RoomSettings.load();
        if (turn > 0) settings = new RoomSettings(settings.maxPlayers(), settings.toStart(),
                new GameTimes(Duration.ofMillis(turn), Duration.ofMillis(comeBack)));
        return new ExportedRoom(new WebRoom(settings, new BrowserTimer(clock), onView::show));
    }
}
