package it.polimi.se2018.web;

import it.polimi.se2018.controller.ManualTimer;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.utils.Json;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.*;

class WebRoomTest {
    private final Map<Integer, Map<?, ?>> views = new TreeMap<>();
    private final ManualTimer timer = new ManualTimer();
    private final WebRoom room = new WebRoom(RoomSettings.load(), timer, (seat, view) -> views.put(seat, parse(view)));

    private static Map<?, ?> parse(String json) {
        try {
            return (Map<?, ?>) Json.parse(json);
        } catch (Json.JsonException ex) {
            throw new AssertionError(json, ex);
        }
    }

    private void startWith(String... names) {
        for (String name : names) room.join(name);
        assertNull(room.start());
    }

    private void chooseWindows() {
        views.keySet().forEach(seat -> room.action(seat, "{\"type\":\"window\",\"index\":0}"));
    }

    private Object notice(int seat, String field) {
        return ((Map<?, ?>) views.get(seat).get("notice")).get(field);
    }

    @Test
    void theSeatsStayTheSameWhenSomeoneLeaves() {
        assertEquals(0, room.join("Ada"));
        assertEquals(1, room.join("Bea"));
        assertEquals(2, room.join(" Carlo  M "));
        room.leave(1);
        assertEquals(1L, views.get(2).get("me"));
        assertThrows(IllegalArgumentException.class, () -> room.join("ADA"));
        assertThrows(IllegalArgumentException.class, () -> room.join("carlo m"));
        assertEquals(1, room.join("Dario"));
        assertEquals(3, room.join(""));
        assertEquals(4, room.join("Elsa"));
        assertEquals(5, room.join("Fabio"));
        assertThrows(IllegalArgumentException.class, () -> room.join("Settimo"));
    }

    @Test
    void oneSeatIsNotEnough() {
        room.join("Ada");
        assertNotNull(room.start());
        assertEquals("lobby", views.get(0).get("phase"));
    }

    @Test
    void theTimesAreTheOnesOfTheServer() {
        startWith("Ada", "Bea");
        assertEquals(90L, views.get(0).get("secondsLeft"));
        chooseWindows();
        room.down(1);
        assertEquals(90L, views.get(0).get("secondsLeft"));
        room.action(0, "{\"type\":\"endTurn\"}");
        assertEquals(60L, views.get(0).get("secondsLeft"));
        assertEquals("Si aspetta il rientro di Bea.", views.get(0).get("prompt"));
        timer.expire();
        assertEquals("end", views.get(0).get("phase"));
        assertNull(views.get(0).get("secondsLeft"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "null", "[", "{}", "{\"type\":\"answer\"}", "{\"type\":\"answer\",\"info\":[1.5]}",
            "{\"type\":\"window\",\"index\":99999999999999999999}", "{\"type\":\"place\"}", "{\"type\":\"answer\",\"info\":[0]}",
            "{\"type\":\"window\",\"index\":4}"})
    void aWrongActionOnlyShowsAnError(String action) {
        startWith("Ada", "Bea");
        room.action(1, action);
        assertEquals("error", notice(1, "kind"));
        assertFalse(notice(1, "text").toString().contains("input"));
        assertEquals("WINDOW", views.get(1).get("request"));
        assertEquals("", notice(0, "text"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"{\"type\":\"window\",\"index\":0}", "{\"type\":\"answer\",\"info\":[0]}"})
    void afterAMoveIgnoredByTheGameTheTurnGoesOn(String action) {
        startWith("Ada", "Bea");
        chooseWindows();
        room.action(0, action);
        assertEquals("error", notice(0, "kind"));
        assertEquals("MOVE", views.get(0).get("request"));
        room.action(1, action);
        assertEquals("error", notice(1, "kind"));
        assertEquals("NONE", views.get(1).get("request"));
    }

    @Test
    void aLateMoveIsNotForTheNextTurn() {
        startWith("Ada", "Bea");
        chooseWindows();
        room.action(0, "{\"type\":\"endTurn\"}");
        Object late = views.get(1).get("turnId");
        timer.expire();
        // the last player of the round plays two turns in a row
        room.action(1, "{\"type\":\"endTurn\",\"turnId\":" + late + "}");
        assertEquals("MOVE", views.get(1).get("request"));
        room.action(1, "{\"type\":\"endTurn\",\"turnId\":" + views.get(1).get("turnId") + "}");
        assertEquals("MOVE", views.get(0).get("request"));
    }

    @Test
    void whoComesBackDoesNotChooseTheWindowAgain() {
        startWith("Ada", "Bea", "Carlo");
        room.down(2);
        room.up(2);
        assertEquals("WINDOW", views.get(2).get("request"));
        room.action(2, "{\"type\":\"window\",\"index\":0}");
        room.down(2);
        room.up(2);
        assertEquals("NONE", views.get(2).get("request"));
        assertEquals("windows", views.get(2).get("phase"));
    }

    @Test
    void theTextsAreWrittenWithTheirSymbols() {
        Map<String, Object> value = Map.of("a\"\\\n", Arrays.asList("è\n", 1L, null, true, List.of(), Map.of()));
        assertEquals(value, parse(JsonWriter.write(value)));
    }
}
