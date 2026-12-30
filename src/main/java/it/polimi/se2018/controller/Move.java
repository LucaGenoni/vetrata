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
 * A move: the effects still to do, one at a time, and the ones done, that can be undone one at a time.
 */
class Move {
    private final GameBoard gameBoard;
    private final int player;
    private final int card;
    private final boolean keepsPlacedDice;
    private final TurnOptions options;
    private final Deque<EffectGame> toDo;
    private final Deque<EffectGame> done = new ArrayDeque<>();
    private boolean fixed;

    /**
     * @param card            tool card in use, or {@link TurnOptions#NO_CARD}.
     * @param keepsPlacedDice true if the player can stop after the first die placed.
     * @param options         what the player could do before this move.
     */
    Move(GameBoard gameBoard, int player, int card, List<EffectGame> effects, boolean keepsPlacedDice, TurnOptions options) {
        this.gameBoard = gameBoard;
        this.player = player;
        this.card = card;
        this.keepsPlacedDice = keepsPlacedDice;
        this.options = options;
        toDo = new ArrayDeque<>(effects);
    }

    int getCard() {
        return card;
    }

    TurnOptions getOptions() {
        return options;
    }

    /**
     * The die drafted for another move is used by this one, and goes back with it.
     */
    void continueFrom(Move draft) {
        done.addAll(draft.done);
    }

    // ---- forward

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
        if (!effect.isFinal()) return;
        done.clear();
        fixed = true;
    }

    // ---- backward

    TurnOptions.Back getBack() {
        for (EffectGame effect : done) {
            if (effect instanceof InsertDice) return TurnOptions.Back.DIE_TO_HAND;
            if (effect.asks()) return TurnOptions.Back.QUESTION;
        }
        if (fixed) return TurnOptions.Back.NONE;
        return card == TurnOptions.NO_CARD ? TurnOptions.Back.DIE_TO_POOL : TurnOptions.Back.CARD;
    }

    /**
     * Goes back to the last question answered by the player.
     *
     * @return false if there was none, so the move has not begun.
     */
    boolean stepBack() throws GameException {
        while (!done.isEmpty()) if (undoLast().asks()) return true;
        return false;
    }

    private EffectGame undoLast() throws GameException {
        EffectGame effect = done.pop();
        effect.undo(gameBoard, player);
        toDo.push(effect);
        return effect;
    }

    /**
     * @return true if what is still to do is optional.
     */
    boolean isEnough() {
        return keepsPlacedDice && !toDo.isEmpty() && done.stream().anyMatch(InsertDice.class::isInstance);
    }

    /**
     * Leaves the move as it is, without a die in hand. If it can't stay halfway it goes back to the beginning, or to
     * the last effect that can't be undone.
     *
     * @return true if something of the move stays.
     */
    boolean leave() throws GameException {
        boolean enough = isEnough();
        while (!done.isEmpty() && !(enough && done.getFirst() instanceof InsertDice)) undoLast();
        return enough || fixed;
    }
}
