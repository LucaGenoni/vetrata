package it.polimi.se2018.model.card;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyDrawANewDiceException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyPlaceANewDiceException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.DiceInHandToolException;
import it.polimi.se2018.model.Player;

/**
 * When a tool card can be used.
 *
 * @param minDiceInWindow  dice that the player must have in the window.
 * @param usesRoundTrack   true if there must be some dice on the round track.
 * @param turn             turn of the round in which it can be used.
 * @param draft            how it relates to the die drafted in the turn.
 */
record ToolRequirement(int minDiceInWindow, boolean usesRoundTrack, Turn turn, Draft draft) {

    enum Turn {ANY, FIRST, SECOND}

    enum Draft {
        /**
         * Works on the drafted die: it drafts one, or takes the one already in hand.
         */
        USES_DRAFTED_DIE,
        /**
         * Only before drafting.
         */
        BEFORE_DRAFTING,
        /**
         * Only after placing the drafted die.
         */
        AFTER_DRAFTING,
        /**
         * It doesn't matter, but there can't be a die waiting in hand.
         */
        EMPTY_HAND
    }

    void check(int round, Player player) throws GameException {
        if (usesRoundTrack && round == 0) throw new GameException("Il tracciato dei round è ancora vuoto");
        if (turn == Turn.FIRST && !player.isFirstTurn()) throw new GameException("Si usa solo nel primo turno del round");
        if (turn == Turn.SECOND && player.isFirstTurn()) throw new GameException("Si usa solo nel secondo turno del round");
        if (player.getPlayerWindowPattern().getNumberOfCellWithDice() < minDiceInWindow)
            throw new GameException(minDiceInWindow == 1 ? "Serve un dado nella vetrata" : "Servono due dadi nella vetrata");
        checkDraft(player);
    }

    /**
     * @return true if after paying the card with a die another die of the draft pool is needed.
     */
    boolean needsDraftPool(Player player) {
        return switch (draft) {
            case USES_DRAFTED_DIE -> player.getHandDice().isEmpty();
            case BEFORE_DRAFTING, AFTER_DRAFTING -> true;
            case EMPTY_HAND -> false;
        };
    }

    private void checkDraft(Player player) throws GameException {
        boolean emptyHand = player.getHandDice().isEmpty();
        switch (draft) {
            case USES_DRAFTED_DIE -> {
                if (player.isHasDrawNewDice() && emptyHand) throw new AlreadyPlaceANewDiceException();
            }
            case BEFORE_DRAFTING -> {
                if (player.isHasDrawNewDice()) throw new AlreadyDrawANewDiceException();
            }
            case AFTER_DRAFTING -> {
                if (!player.isHasPlaceANewDice()) throw new GameException("Prima scegli e piazza un dado");
            }
            case EMPTY_HAND -> {
                if (!emptyHand) throw new DiceInHandToolException();
            }
        }
    }
}
