package it.polimi.se2018.controller;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.effect.EffectGame;
import it.polimi.se2018.model.effect.InsertDice;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * A move in progress: the effects still to do, one at a time, and the ones to undo if the player stops.
 */
class Move {
    private final GameBoard gameBoard;
    private final int player;
    private final boolean keepsPlacedDice;
    private final Deque<EffectGame> toDo;
    private final Deque<EffectGame> done = new ArrayDeque<>();

    /**
     * @param keepsPlacedDice true if the dice already placed stay there when the player stops.
     */
    Move(GameBoard gameBoard, int player, List<EffectGame> effects, boolean keepsPlacedDice) {
        this.gameBoard = gameBoard;
        this.player = player;
        this.keepsPlacedDice = keepsPlacedDice;
        toDo = new ArrayDeque<>(effects);
    }

    /**
     * Applies all the effects that don't need the player.
     *
     * @return the next request for the player, null if the move is complete.
     */
    EventClient advance() throws GameException {
        while (!toDo.isEmpty()) {
            EventClient request = toDo.getFirst().eventViewToAsk();
            if (request != null) return request;
            apply(null);
        }
        return null;
    }

    /**
     * Applies the effect that was waiting for the player.
     *
     * @throws GameException if the answer is not allowed, the effect is still waiting.
     */
    void answer(int[] info) throws GameException {
        apply(info);
    }

    private void apply(int[] info) throws GameException {
        EffectGame effect = toDo.getFirst();
        effect.doEffect(gameBoard, player, info);
        toDo.removeFirst();
        done.push(effect);
        if (keepsPlacedDice && effect instanceof InsertDice) done.clear();
    }

    /**
     * Puts the dice of the window back where they were.
     */
    void undo() throws GameException {
        while (!done.isEmpty()) done.pop().undo(gameBoard, player);
    }
}
