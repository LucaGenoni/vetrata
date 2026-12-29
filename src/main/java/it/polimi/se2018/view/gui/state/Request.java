package it.polimi.se2018.view.gui.state;

/**
 * What the server is waiting for from this player.
 */
public enum Request {
    /**
     * Nothing: it is the turn of someone else, or the last answer is on its way.
     */
    NONE,
    WINDOW,
    /**
     * The turn is open: the player picks a move.
     */
    MOVE,
    TOOL_CARD,
    DRAFT_DIE,
    CELL,
    TRACK_DIE,
    VALUE,
    /**
     * Increase or decrease the value of the die by one.
     */
    STEP;

    /**
     * @return true in the middle of a move, which can be cancelled.
     */
    public boolean isMoveInProgress() {
        return this != NONE && this != WINDOW && this != MOVE;
    }
}
