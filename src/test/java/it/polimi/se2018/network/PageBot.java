package it.polimi.se2018.network;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Plays at random from the web page, only with what the view says.
 */
class PageBot {
    private static final int MAX_ANSWERS = 40;

    private final Random random;
    private final PageClient page;
    private final Set<Object> secretColors = new HashSet<>();
    private Object turn;
    private int moves;
    private int answers;

    PageBot(int port, int index) {
        random = new Random(index);
        page = PageClient.enter(port, "Page" + index, "token-of-page-00" + index);
    }

    /**
     * @return the podium: for each player the name and the points.
     */
    List<String> play() {
        while (true) {
            Map<?, ?> view = (Map<?, ?>) page.await("view").get("view");
            for (Object card : (List<?>) view.get("objectives")) secretColors.add(((Map<?, ?>) card).get("color"));
            if (view.get("podium") instanceof Map<?, ?> podium) {
                assertEquals(2, secretColors.size(), "One secret and the null of the public ones");
                assertTrue(secretColors.contains(null));
                return ((List<?>) podium.get("rows")).stream().map(row -> (Map<?, ?>) row)
                        .map(row -> row.get("player") + " " + List.copyOf((List<?>) row.get("values"))).toList();
            }
            String action = answerTo(view);
            if (action != null) page.send("{\"t\":\"action\",\"action\":{" + action + ",\"turnId\":" + view.get("turnId") + "}}");
        }
    }

    private String answerTo(Map<?, ?> view) {
        if (!view.get("turnId").equals(turn)) {
            turn = view.get("turnId");
            moves = 0;
        }
        return switch ((String) view.get("request")) {
            case "WINDOW" -> "\"type\":\"window\",\"index\":" + random.nextInt(4);
            case "MOVE" -> {
                answers = 0;
                yield switch (moves++) {
                    case 0 -> "\"type\":\"tool\"";
                    case 1 -> "\"type\":\"place\"";
                    default -> "\"type\":\"endTurn\"";
                };
            }
            case "TOOL_CARD" -> "\"type\":\"toolCard\",\"index\":" + random.nextInt(3);
            case "DRAFT_DIE" -> answer(random.nextInt(9));
            case "CELL" -> answer(random.nextInt(4), random.nextInt(5));
            case "TRACK_DIE" -> answer(random.nextInt(10), random.nextInt(3));
            case "VALUE" -> answer(random.nextInt(1, 7));
            case "STEP" -> answer(random.nextBoolean() ? 1 : -1);
            default -> null;
        };
    }

    private String answer(Integer... info) {
        if (answers++ > MAX_ANSWERS) return "\"type\":\"endTurn\"";
        return "\"type\":\"answer\",\"info\":" + List.of(info);
    }
}
