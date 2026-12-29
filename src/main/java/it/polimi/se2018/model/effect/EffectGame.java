package it.polimi.se2018.model.effect;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.exception.effect_exception.NumberInfoWrongException;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.model.GameBoard;

/**
 * One step of a move (Command pattern). A move is a list of effects: each one can ask the player for some numbers and
 * then changes the game board. An instance is used only once, so it can remember what is needed to undo it.
 */
public abstract class EffectGame {
    private final int numberOfInfo;

    /**
     * @param numberOfInfo how many numbers the effect needs from the player.
     */
    EffectGame(int numberOfInfo) {
        this.numberOfInfo = numberOfInfo;
    }

    /**
     * Applies the effect.
     *
     * @param idPlayer player that makes the move.
     * @param infoMove answer of the player to {@link #eventViewToAsk()}, null if nothing was asked.
     * @throws GameException if the move is not allowed, the game board doesn't change.
     */
    public final void doEffect(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException {
        int received = infoMove == null ? 0 : infoMove.length;
        if (received != numberOfInfo) throw new NumberInfoWrongException();
        apply(gameBoard, idPlayer, infoMove);
    }

    abstract void apply(GameBoard gameBoard, int idPlayer, int[] infoMove) throws GameException;

    /**
     * Undoes the effect, when the move that contains it is interrupted.
     */
    public void undo(GameBoard gameBoard, int idPlayer) throws GameException {
    }

    /**
     * @return true if the effect needs an answer of the player.
     */
    public boolean asks() {
        return numberOfInfo > 0;
    }

    /**
     * @return true if the effect shows something new, as a roll: after it the move can't go back.
     */
    public boolean isFinal() {
        return false;
    }

    /**
     * @return the request for the player, null if the effect doesn't need an answer.
     */
    public EventClient eventViewToAsk(GameBoard gameBoard, int idPlayer) {
        return null;
    }
}
