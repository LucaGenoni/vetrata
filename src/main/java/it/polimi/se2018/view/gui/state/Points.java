package it.polimi.se2018.view.gui.state;

import java.util.ArrayList;
import java.util.List;

/**
 * The points that a player would have if the game ended now, or how a die would change them.
 *
 * @param objectives points of each objective, in the same order of {@link GameState#getObjectives()}.
 * @param tokens     points of the tokens left.
 * @param emptyCells points lost for the empty cells.
 */
public record Points(List<Integer> objectives, int tokens, int emptyCells, int total) {

    /**
     * @param info player, private objective, public objectives, tokens, empty cells and total.
     */
    static Points of(int[] info) {
        List<Integer> objectives = new ArrayList<>();
        for (int i = 2; i < info.length - 3; i++) objectives.add(info[i]);
        objectives.add(info[1]);
        return new Points(List.copyOf(objectives), info[info.length - 3], info[info.length - 2], info[info.length - 1]);
    }

    public int ofObjectives() {
        return objectives.stream().mapToInt(Integer::intValue).sum();
    }
}
