package it.polimi.se2018.web;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;
import org.json.simple.parser.JSONParser;
import org.json.simple.parser.ParseException;

import java.util.List;
import java.util.Map;

/**
 * Reads the action of a player. It checks only the form: what is allowed is up to the controller.
 */
public final class ActionReader {
    private static final int MAX_LENGTH = 200;
    private static final String WRONG = "Mossa non valida.";

    private ActionReader() {
    }

    /**
     * @throws IllegalArgumentException if it is not an action, with a message for the player.
     */
    static EventController read(String json) {
        if (json == null || json.length() > MAX_LENGTH) throw new IllegalArgumentException(WRONG);
        try {
            return readParsed(new JSONParser().parse(json));
        } catch (ParseException | NumberFormatException ex) {
            throw new IllegalArgumentException(WRONG, ex);
        }
    }

    /**
     * @param json the action, already parsed.
     * @throws IllegalArgumentException if it is not an action, with a message for the player.
     */
    public static EventController readParsed(Object json) {
        if (!(json instanceof Map<?, ?> action)) throw new IllegalArgumentException(WRONG);
        try {
            EventController event = event(action);
            if (action.get("turnId") != null) event.setTurn(number(action.get("turnId")));
            return event;
        } catch (RuntimeException ex) {
            throw new IllegalArgumentException(WRONG, ex);
        }
    }

    private static EventController event(Map<?, ?> action) {
        return switch (String.valueOf(action.get("type"))) {
            case "window" -> {
                ControllerSelectInitialWindowPatternCard event = new ControllerSelectInitialWindowPatternCard();
                event.setSelectedIndex(number(action.get("index")));
                yield event;
            }
            case "place" -> action.get("index") == null ? new ControllerMoveDrawAndPlaceDie()
                    : new ControllerMoveDrawAndPlaceDie(number(action.get("index")));
            case "tool" -> new ControllerMoveUseToolCard();
            case "toolCard" -> {
                ControllerSelectToolCard event = new ControllerSelectToolCard();
                event.setIndexToolCard(number(action.get("index")));
                yield event;
            }
            case "answer" -> {
                ControllerInfoEffect event = new ControllerInfoEffect();
                event.setInfo(((List<?>) action.get("info")).stream().mapToInt(ActionReader::number).toArray());
                yield event;
            }
            case "enough" -> new ControllerEnough();
            case "pause" -> new ControllerBreak(true);
            case "resume" -> new ControllerBreak(false);
            case "cancel" -> new ControllerUndoDiceInsert();
            case "endTurn" -> new ControllerEndTurn();
            default -> throw new IllegalArgumentException("Unknown action");
        };
    }

    private static int number(Object value) {
        if (value instanceof Long number && number.intValue() == number) return number.intValue();
        throw new IllegalArgumentException("Not an integer");
    }
}
