package it.polimi.se2018.web;

import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.view.gui.state.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Writes in JSON what a player sees, for the page that draws it.
 *
 * @param dealt       true if the cards have been dealt.
 * @param secondsLeft null if there is no countdown.
 */
public record ViewWriter(GameState state, boolean dealt, Integer secondsLeft) {

    public String write() {
        Map<String, Object> view = new LinkedHashMap<>();
        view.put("phase", phase());
        view.put("me", state.getMe());
        view.put("players", players());
        view.put("prompt", dealt ? state.getPrompt() : lobbyPrompt());
        view.put("notice", Map.of("text", state.getNotice().text(),
                "kind", state.getNotice().kind().name().toLowerCase(Locale.ROOT)));
        view.put("request", state.getRequest().name());
        view.put("secondsLeft", secondsLeft);
        view.put("turnId", state.getTurnId());
        view.put("round", state.getRound());
        view.put("rounds", state.getNumberOfRounds());
        view.put("turn", state.getTurn());
        view.put("turns", state.getNumberOfTurns());
        view.put("windows", state.getWindowChoices().stream().map(window -> window(window, false)).toList());
        view.put("toolCards", state.getToolCards().stream().map(card -> card(card, "cost")).toList());
        view.put("objectives", state.getObjectives().stream().map(ViewWriter::objective).toList());
        view.put("draftPool", dice(state.getDraftPool()));
        view.put("roundTrack", state.getRoundTrack().stream().map(ViewWriter::dice).toList());
        view.put("points", state.getPoints().isPresent() ? state.getPoints().getAsInt() : null);
        view.put("podium", podium());
        return JsonWriter.write(view);
    }

    private String phase() {
        if (!dealt) return "lobby";
        if (state.isEnded()) return "end";
        return state.isStarted() ? "play" : "windows";
    }

    private String lobbyPrompt() {
        return state.getPlayers().size() < RoomSettings.MIN_PLAYERS
                ? "Attendi che entri almeno un altro giocatore."
                : "Attendi l'inizio della partita.";
    }

    private List<Map<String, Object>> players() {
        List<Map<String, Object>> players = new ArrayList<>();
        for (PlayerState player : state.getPlayers()) {
            int index = players.size();
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("name", player.name());
            json.put("online", state.isOnline(index));
            json.put("playing", state.isPlaying(index));
            json.put("tokens", player.tokens());
            json.put("window", player.window() == null ? null : window(player.window(), index == state.getMe()));
            json.put("hand", dice(player.hand()));
            players.add(json);
        }
        return players;
    }

    private Map<String, Object> window(WindowState window, boolean mine) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("name", window.name());
        json.put("difficulty", window.difficulty());
        json.put("rows", window.rows().stream().map(row -> row.stream().map(cell -> cell(cell, mine)).toList()).toList());
        return json;
    }

    private Map<String, Object> cell(CellState cell, boolean mine) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("die", cell.die() == null ? null : die(cell.die()));
        json.put("value", cell.value());
        json.put("color", name(cell.color()));
        json.put("selectable", mine && state.isSelectable(cell));
        return json;
    }

    private static List<Map<String, Object>> dice(List<Die> dice) {
        return dice.stream().map(ViewWriter::die).toList();
    }

    private static Map<String, Object> die(Die die) {
        return Map.of("value", die.value(), "color", name(die.color()));
    }

    private static Map<String, Object> card(CardState card, String amount) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("name", card.name());
        json.put("description", card.description());
        json.put(amount, card.amount());
        return json;
    }

    private static Map<String, Object> objective(CardState card) {
        Map<String, Object> json = card(card, "points");
        json.put("color", name(card.color()));
        return json;
    }

    private Map<String, Object> podium() {
        Podium podium = state.getPodium();
        if (podium == null) return null;
        return Map.of("columns", podium.labels(), "rows", podium.lines().stream()
                .map(line -> Map.of("player", line.player(), "values", line.points())).toList());
    }

    private static String name(DiceColor color) {
        return color == null ? null : color.name();
    }
}
