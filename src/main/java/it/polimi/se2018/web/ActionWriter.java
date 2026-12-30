package it.polimi.se2018.web;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.ControllerVisitor;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.EventController;
import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.*;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Writes a move as {@link ActionReader} reads it.
 */
public final class ActionWriter implements ControllerVisitor {
    private final Map<String, Object> action = new LinkedHashMap<>();

    private ActionWriter() {
    }

    /**
     * @throws IllegalArgumentException if it is not a move that a page could make.
     */
    public static Map<String, Object> write(EventController event) {
        ActionWriter writer = new ActionWriter();
        event.acceptInGame(writer);
        if (event.getTurn() != 0) writer.action.put("turnId", (long) event.getTurn());
        ActionReader.read(JsonWriter.write(writer.action));
        return writer.action;
    }

    private void type(String type) {
        action.put("type", type);
    }

    private void type(String type, int index) {
        type(type);
        action.put("index", (long) index);
    }

    @Override
    public void visit(ControllerSelectInitialWindowPatternCard event) {
        type("window", event.getSelectedIndex());
    }

    @Override
    public void visit(ControllerMoveDrawAndPlaceDie event) {
        if (event.isDieChosen()) type("place", event.getDie());
        else type("place");
    }

    @Override
    public void visit(ControllerMoveUseToolCard event) {
        type("tool");
    }

    @Override
    public void visit(ControllerSelectToolCard event) {
        type("toolCard", event.getIndexToolCard());
    }

    @Override
    public void visit(ControllerInfoEffect event) {
        type("answer");
        action.put("info", event.getInfo() == null ? null : Arrays.stream(event.getInfo()).mapToObj(Long::valueOf).toList());
    }

    @Override
    public void visit(ControllerEnough event) {
        type("enough");
    }

    @Override
    public void visit(ControllerBreak event) {
        type(event.isStart() ? "pause" : "resume");
    }

    @Override
    public void visit(ControllerUndoDiceInsert event) {
        type("cancel");
    }

    @Override
    public void visit(ControllerEndTurn event) {
        type("endTurn");
    }
}
