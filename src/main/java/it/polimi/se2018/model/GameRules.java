package it.polimi.se2018.model;

/**
 * What changes between a game among players and the solo mode.
 *
 * @param solo               true for the solo mode: no tokens, no time, the tool cards are paid with a die and the
 *                           round track is the score to beat.
 * @param publicCards        public objectives on the table.
 * @param toolCards          tool cards on the table.
 * @param dicePerRound       dice drawn at the beginning of each round.
 * @param pointsPerEmptyCell points lost for each empty cell.
 */
public record GameRules(boolean solo, int publicCards, int toolCards, int dicePerRound, int pointsPerEmptyCell) {
    /** The dice, the windows and the secret objectives are enough for them. */
    public static final int MAX_PLAYERS = 6;
    public static final int EASIEST = 5;

    /**
     * @return the rules of a game among two or more players.
     */
    public static GameRules forPlayers(int players) {
        return new GameRules(false, 3, 3, 2 * players + 1, 1);
    }

    /**
     * @param difficulty from 1, the hardest, to {@link #EASIEST}: it is the number of tool cards.
     */
    public static GameRules solo(int difficulty) {
        if (difficulty < 1 || difficulty > EASIEST) throw new IllegalArgumentException("Questa difficoltà non esiste.");
        return new GameRules(true, 2, difficulty, 4, 3);
    }
}
