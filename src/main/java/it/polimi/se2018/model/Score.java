package it.polimi.se2018.model;

import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;

import java.util.Arrays;
import java.util.Comparator;

/**
 * The points of a player.
 *
 * @param player     index of the player.
 * @param privatePoints points of the private objective.
 * @param publicPoints  points of each public objective.
 * @param favorTokens   tokens left, one point each.
 * @param emptyCells    points lost for the empty cells of the window: one each, more in the solo mode.
 */
record Score(int player, int privatePoints, int[] publicPoints, int favorTokens, int emptyCells) {

    static Score of(int index, Player player, ObjectivePublicCard[] publicCards) {
        return of(index, player, player.getPlayerWindowPattern(), publicCards);
    }

    /**
     * @param window what the window of the player would be.
     */
    static Score of(int index, Player player, WindowPatternCard window, ObjectivePublicCard[] publicCards) {
        return of(index, player, window, publicCards, 1);
    }

    static Score of(int index, Player player, WindowPatternCard window, ObjectivePublicCard[] publicCards,
                    int pointsPerEmptyCell) {
        int[] publicPoints = Arrays.stream(publicCards).mapToInt(card -> card.calculatePoint(window)).toArray();
        return new Score(index, player.getPrivateObject().calculatePoint(window), publicPoints,
                player.getFavorToken(), pointsPerEmptyCell * window.getNumberOfEmptyCell());
    }

    /**
     * @return the points without the ones of the private objective, which the others must not know.
     */
    int publicTotal() {
        return total() - privatePoints;
    }

    int total() {
        return privatePoints + Arrays.stream(publicPoints).sum() + favorTokens - emptyCells;
    }

    /**
     * From the winner to the last. The ties are broken by the points of the private objective, then by the tokens left,
     * then by the reverse order of the players in the last round.
     *
     * @param lastStartPlayer player that started the last round.
     */
    static Comparator<Score> ranking(int lastStartPlayer, int numberOfPlayers) {
        return Comparator.comparingInt(Score::total)
                .thenComparingInt(Score::privatePoints)
                .thenComparingInt(Score::favorTokens)
                .thenComparingInt(score -> Math.floorMod(score.player - lastStartPlayer, numberOfPlayers))
                .reversed();
    }

    /**
     * @return what each number of {@link #toArray()} is.
     */
    static String[] description(ObjectivePublicCard[] publicCards) {
        String[] description = new String[publicCards.length + 5];
        int i = 0;
        description[i++] = "Giocatore";
        description[i++] = "Obiettivo segreto";
        for (ObjectivePublicCard card : publicCards) description[i++] = card.getName();
        description[i++] = "Segnalini rimasti";
        description[i++] = "Caselle vuote";
        description[i] = "Punti totali";
        return description;
    }

    int[] toArray() {
        int[] info = new int[publicPoints.length + 5];
        int i = 0;
        info[i++] = player;
        info[i++] = privatePoints;
        for (int points : publicPoints) info[i++] = points;
        info[i++] = favorTokens;
        info[i++] = emptyCells;
        info[i] = total();
        return info;
    }
}
