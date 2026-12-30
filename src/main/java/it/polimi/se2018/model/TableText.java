package it.polimi.se2018.model;

import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * What is on the table and everybody can see, in one line: draft pool, round track, costs of the tool cards, then
 * tokens and dice of each player. The clients write the same line from what they know, the web page in docs/table.mjs.
 */
public final class TableText {
    private static final String EMPTY = ".";

    private TableText() {
    }

    public static String of(GameBoard board) {
        // at the end the last dice are on the round track
        return write(board.isOver() ? "" : dice(board.getDicePool()),
                Arrays.stream(board.getRoundTrack()).map(dice -> dice == null ? "" : dice(dice)).toList(),
                Arrays.stream(board.getToolCard()).map(ToolCard::getFavorToken).toList(),
                Arrays.stream(board.getPlayer()).map(player -> player(player.getFavorToken(), cells(player.getPlayerWindowPattern()))).toList());
    }

    public static String write(String draftPool, List<String> roundTrack, List<Integer> costs, List<String> players) {
        return draftPool + "|" + String.join("/", roundTrack) + "|"
                + costs.stream().map(String::valueOf).collect(Collectors.joining(",")) + "|" + String.join("|", players);
    }

    public static String player(int tokens, String cells) {
        return tokens + ":" + cells;
    }

    public static String die(DiceColor color, int value) {
        return color.name().charAt(0) + String.valueOf(value);
    }

    /**
     * @return the text of a cell without a die.
     */
    public static String emptyCell() {
        return EMPTY;
    }

    private static String dice(List<Dice> dice) {
        return dice.stream().map(die -> die(die.getColor(), die.getValue())).collect(Collectors.joining());
    }

    private static String cells(WindowPatternCard window) {
        return Arrays.stream(window.getMatrix()).flatMap(Arrays::stream).map(Cell::getDice)
                .map(die -> die == null ? EMPTY : die(die.getColor(), die.getValue())).collect(Collectors.joining());
    }

    /**
     * A short sum that finds mistakes, not frauds: those are looked for at the end, playing the game again.
     */
    public static String sum(String text) {
        int one = 7;
        int other = 0x811c9dc5;
        for (int i = 0; i < text.length(); i++) {
            one = one * 31 + text.charAt(i);
            other = (other ^ text.charAt(i)) * 16777619;
        }
        return Integer.toHexString(one) + "-" + Integer.toHexString(other);
    }
}
