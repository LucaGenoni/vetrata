package it.polimi.se2018.view.gui.state;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

/**
 * The final ranking, from the first player to the last.
 *
 * @param labels meaning of each point of a line.
 */
public record Podium(List<String> labels, List<Line> lines) {

    public record Line(int player, List<Integer> points) {
    }

    /**
     * In the event the first number of each player is his index, the others match the descriptions.
     */
    static Podium of(int[][] sortedPlayers, IntFunction<String> description) {
        List<Line> lines = Arrays.stream(sortedPlayers).map(Podium::line).toList();
        int columns = sortedPlayers.length == 0 ? 1 : sortedPlayers[0].length;
        List<String> labels = IntStream.range(1, columns).mapToObj(description).toList();
        return new Podium(labels, lines);
    }

    private static Line line(int[] info) {
        return new Line(info[0], Arrays.stream(info).skip(1).boxed().toList());
    }
}
