package it.polimi.se2018.web;

import it.polimi.se2018.model.card.ToolPrice;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.network.server.room.RoomSettings;
import it.polimi.se2018.view.gui.state.*;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.IntStream;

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
        view.put("windows", state.getWindowChoices().stream().map(window -> window(window, (_, _) -> false)).toList());
        view.put("toolCards", toolCards());
        view.put("objectives", state.getObjectives().stream().map(ViewWriter::objective).toList());
        view.put("draftPool", dice(state.getDraftPool()));
        view.put("roundTrack", state.getRoundTrack().stream().map(ViewWriter::dice).toList());
        view.put("choices", choices());
        view.put("points", state.getPoints() == null ? null : state.getPoints().total());
        view.put("score", score());
        view.put("breakOwner", state.isOnBreak() ? state.getBreakOwner() : null);
        view.put("podium", podium());
        view.put("check", state.getCheck() == null ? null : Map.of("round", state.getCheck().getRound(), "sum", state.getCheck().getSum()));
        if (state.isSolo()) view.put("solo", Map.of("target", state.getTarget(), "won", state.isSoloWon()));
        return JsonWriter.write(view);
    }

    /**
     * In the solo mode the cost is 0 for a card already used, and there is also the die that pays it.
     */
    private List<Map<String, Object>> toolCards() {
        List<Map<String, Object>> cards = state.getToolCards().stream().map(card -> card(card, "cost")).toList();
        if (!state.isSolo()) return cards;
        for (int i = 0; i < cards.size(); i++) {
            ToolPrice price = state.getPrice(i);
            Map<String, Object> json = new LinkedHashMap<>();
            json.put("color", name(price.color()));
            json.put("value", price.value());
            json.put("die", price.die());
            cards.get(i).put("price", json);
        }
        return cards;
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
            json.put("publicPoints", player.publicPoints());
            json.put("position", state.getPosition(index));
            json.put("sources", player.window() == null ? List.of() : sources(index));
            // the game is over: nothing is secret any more
            json.put("secret", player.secret() == null ? null : objective(player.secret()));
            json.put("secretSources", player.secret() == null ? null : marks(index, state.getSecretSources(index)));
            json.put("window", player.window() == null ? null : window(player.window(), index == state.getMe() ? state::canChooseCell : (_, _) -> false));
            json.put("hand", dice(player.hand()));
            players.add(json);
        }
        return players;
    }

    /**
     * What this player can do now, the rest of the view is the same for all.
     */
    private Map<String, Object> choices() {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("dice", state.getDraftPool().stream().map(state::canTakeDie).toList());
        List<Map<String, Object>> cards = new ArrayList<>();
        for (int i = 0; i < state.getToolCards().size(); i++) {
            cards.add(Map.of("usable", state.canUseCard(i), "inUse", state.isCardInUse(i), "problem", state.getCardProblem(i)));
        }
        json.put("cards", cards);
        json.put("gains", gains());
        json.put("back", state.getBackText());
        json.put("enough", state.isEnough());
        json.put("changeBreak", dealt && state.canChangeBreak());
        json.put("onlyPass", state.hasOnlyToPass());
        return json;
    }

    /**
     * For each cell of the window, how the die in hand changes the points there or null.
     */
    private List<List<Object>> gains() {
        List<List<Object>> rows = new ArrayList<>();
        if (state.getRequest() != Request.CELL || state.me().window() == null) return rows;
        for (List<CellState> cells : state.me().window().rows()) {
            List<Object> row = new ArrayList<>();
            for (int column = 0; column < cells.size(); column++) {
                Points gain = state.getGain(rows.size(), column);
                row.add(gain == null ? null : Map.of("total", gain.total(), "objectives", gain.objectives(), "text", state.explain(gain)));
            }
            rows.add(row);
        }
        return rows;
    }

    private Map<String, Object> score() {
        Points points = state.getPoints();
        if (points == null) return null;
        return Map.of("objectives", points.objectives(), "tokens", points.tokens(), "emptyCells", points.emptyCells(),
                "total", points.total());
    }

    /**
     * For each objective that this player can know, the mark of the cells that give its points, by "row,column".
     */
    private List<Map<String, Object>> sources(int player) {
        return IntStream.range(0, state.getObjectives().size()).filter(objective -> state.knowsSources(player, objective))
                .mapToObj(objective -> marks(player, state.getSources(player, objective))).toList();
    }

    private Map<String, Object> marks(int player, Map<Integer, String> sources) {
        int columns = state.getPlayers().get(player).window().rows().getFirst().size();
        Map<String, Object> marks = new LinkedHashMap<>();
        sources.forEach((cell, mark) -> marks.put(cell / columns + "," + cell % columns, mark));
        return marks;
    }

    private Map<String, Object> window(WindowState window, WindowPatternCard.CellCondition selectable) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("name", window.name());
        json.put("difficulty", window.difficulty());
        List<List<Map<String, Object>>> rows = new ArrayList<>();
        for (List<CellState> cells : window.rows()) {
            int row = rows.size();
            rows.add(IntStream.range(0, cells.size())
                    .mapToObj(column -> cell(cells.get(column), selectable.test(row, column))).toList());
        }
        json.put("rows", rows);
        return json;
    }

    private static Map<String, Object> cell(CellState cell, boolean selectable) {
        Map<String, Object> json = new LinkedHashMap<>();
        json.put("die", cell.die() == null ? null : die(cell.die()));
        json.put("value", cell.value());
        json.put("color", name(cell.color()));
        json.put("selectable", selectable);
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
        json.put("picture", card.picture());
        json.put("name", card.name());
        json.put("description", card.description());
        json.put(amount, card.amount());
        return json;
    }

    private static Map<String, Object> objective(CardState card) {
        Map<String, Object> json = card(card, "points");
        json.put("color", name(card.color()));
        json.put("secret", card.isSecret());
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
