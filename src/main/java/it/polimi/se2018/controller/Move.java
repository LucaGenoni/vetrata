package it.polimi.se2018.controller;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_controller.TurnOptions;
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
    private final int card;
    private final boolean keepsPlacedDice;
    private final Deque<EffectGame> toDo;
    private final Deque<EffectGame> done = new ArrayDeque<>();
    private boolean canGoBack = true;
    private boolean enough;

    /**
     * @param card            tool card in use, or {@link TurnOptions#NO_CARD}.
     * @param keepsPlacedDice true if the dice already placed stay there when the player stops.
     */
    Move(GameBoard gameBoard, int player, int card, List<EffectGame> effects, boolean keepsPlacedDice) {
        this.gameBoard = gameBoard;
        this.player = player;
        this.card = card;
        this.keepsPlacedDice = keepsPlacedDice;
        toDo = new ArrayDeque<>(effects);
    }

    int getCard() {
        return card;
    }

    /**
     * The die drafted for another move is used by this one, and goes back with it.
     */
    void continueFrom(Move draft) {
        done.addAll(draft.done);
    }

    TurnOptions.Stop getStop() {
        if (canGoBack) return TurnOptions.Stop.UNDO;
        return enough ? TurnOptions.Stop.ENOUGH : TurnOptions.Stop.NONE;
    }

    /**
     * Applies all the effects that don't need the player.
     *
     * @return the next request for the player, null if the move is complete.
     */
    EventClient advance() throws GameException {
        while (!toDo.isEmpty()) {
            EventClient request = toDo.getFirst().eventViewToAsk(gameBoard, player);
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
        boolean placed = keepsPlacedDice && effect instanceof InsertDice;
        if (!placed && !effect.isFinal()) return;
        done.clear();
        canGoBack = false;
        enough = placed;
    }

    /**
     * Goes back to the last point that can't change: the beginning, if nothing new was shown.
     */
    void undo() throws GameException {
        while (!done.isEmpty()) done.pop().undo(gameBoard, player);
    }
}
