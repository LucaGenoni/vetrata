package it.polimi.se2018.view.cli;

import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.dice.DiceStack;
import it.polimi.se2018.network.discovery.FoundServer;
import it.polimi.se2018.view.UIInterface;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static it.polimi.se2018.view.cli.Terminal.Color.*;

/**
 * Builds the texts shown to the player, without printing them.
 * A color always comes with its letter: the console may not show colors, and not everyone tells them apart.
 *
 * @author Matteo Formentin
 */
class CliMessage {
    static final String LEGEND = "R rosso  G giallo  V verde  B blu  P viola   .R solo dadi rossi  .4 solo dadi da 4";

    private static final String ESCAPE_CODES = "\u001B\\[[0-9;]*m";
    private static final String WINDOW_GAP = "    ";
    private static final int WINDOWS_PER_ROW = 2;
    private static final int PLAYER_WIDTH = 16;
    // with 5 or 6 players the windows of the others go side by side and the ranking in blocks, to stay in 80 columns
    private static final int SMALL_GAME = 4;
    private static final int PLAYERS_PER_BLOCK = 2;
    private static final int LONG_NAME_WIDTH = 24;
    private static final int DICE_PER_LINE = 8;

    private static final String LOGO = """
              __      __ ______  _______  _____             _______
              \\ \\    / /|  ____||__   __||  __ \\     /\\    |__   __|    /\\
               \\ \\  / / | |__      | |   | |__) |   /  \\      | |      /  \\
                \\ \\/ /  |  __|     | |   |  _  /   / /\\ \\     | |     / /\\ \\
                 \\  /   | |____    | |   | | \\ \\  / ____ \\    | |    / ____ \\
                  \\/    |______|   |_|   |_|  \\_\\/_/    \\_\\   |_|   /_/    \\_\\
            """;

    private CliMessage() {
    }

    static String splash() {
        return "\n" + paint(RED, LOGO)
                + "Un gioco di dadi realizzato da Matteo Formentin, Luca Genoni e Davide Mammarella\n";
    }

    //--------------------------
    //  DICE
    //--------------------------

    static String error(String message) {
        return paint(RED, message);
    }

    static String success(String message) {
        return paint(GREEN, message);
    }

    /**
     * @return the servers of the network, numbered from 1.
     */
    static String servers(List<FoundServer> servers) {
        return join(servers.size(), "\n", i -> (i + 1) + ") " + server(servers.get(i)));
    }

    private static String server(FoundServer server) {
        String place = server.isThisComputer() ? "questo computer" : server.host();
        String room = server.waitingPlayers() == 0 ? "sala vuota" : server.waitingPlayers() + " in attesa";
        return server.name() + " (" + place + ", porta " + server.port() + "), " + room;
    }

    static String title(String text) {
        return paint(CYAN, "--- " + text + " ---");
    }

    static String dice(Dice dice) {
        return paint(ansiColor(dice.getColor()), "" + dice.getValue() + letter(dice.getColor()));
    }

    /**
     * @return the dice with their position from 1, as the player has to type it.
     */
    static String diceList(DiceStack stack) {
        if (stack == null || stack.isEmpty()) return "nessun dado";
        // only the games of 5 or 6 players have so many dice together
        int perLine = stack.size() > 2 * SMALL_GAME + 1 ? DICE_PER_LINE : stack.size();
        return join(stack.size(), "", i -> (i == 0 ? "" : i % perLine == 0 ? "\n           " : "   ")
                + (i + 1) + ") " + dice(stack.get(i)));
    }

    static String hand(DiceStack hand) {
        return hand.isEmpty() ? "nessuno" : hand.stream().map(CliMessage::dice).collect(Collectors.joining(" "));
    }

    static String roundTrack(CliGame game) {
        int filled = game.filledRounds();
        if (filled == 0) return "Il tracciato dei round è ancora vuoto.";
        return join(filled, "\n", i -> String.format("Round %2d:  %s", i + 1, diceList(game.roundTrack[i])));
    }

    //--------------------------
    //  WINDOWS
    //--------------------------

    static String window(String title, WindowPatternCard card) {
        return String.join("\n", windowLines(title, card));
    }

    /**
     * @return the windows to choose from, numbered from 1.
     */
    static String windowsToChoose(WindowPatternCard[] cards) {
        List<List<String>> windows = IntStream.range(0, cards.length)
                .mapToObj(i -> windowLines((i + 1) + ") ", cards[i])).toList();
        int width = windows.stream().flatMap(List::stream).mapToInt(CliMessage::visibleLength).max().orElse(0);
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < windows.size(); i += WINDOWS_PER_ROW) {
            text.append(sideBySide(windows.subList(i, Math.min(i + WINDOWS_PER_ROW, windows.size())), width))
                    .append("\n\n");
        }
        return text.toString();
    }

    static String opponents(CliGame game) {
        if (game.names.length > SMALL_GAME) return manyOpponents(game);
        return IntStream.range(0, game.names.length)
                .filter(i -> i != game.myIndex)
                .mapToObj(i -> window(game.name(i) + " (segnalini: " + game.tokens.getOrDefault(i, 0)
                                + ", punti senza l'obiettivo segreto: " + game.publicPoints.getOrDefault(i, 0) + ")\n",
                        game.windows.get(i)))
                .collect(Collectors.joining("\n\n"));
    }

    private static String manyOpponents(CliGame game) {
        List<List<String>> blocks = IntStream.range(0, game.names.length).filter(i -> i != game.myIndex).mapToObj(i -> {
            List<String> lines = new ArrayList<>(List.of(game.name(i), "segnalini " + game.tokens.getOrDefault(i, 0)
                    + ", punti visibili " + game.publicPoints.getOrDefault(i, 0)));
            lines.addAll(windowLines("", game.windows.get(i)));
            return lines;
        }).toList();
        int width = blocks.stream().flatMap(List::stream).mapToInt(CliMessage::visibleLength).max().orElse(0);
        return join((blocks.size() + 1) / WINDOWS_PER_ROW, "\n\n", row -> sideBySide(
                blocks.subList(row * WINDOWS_PER_ROW, Math.min((row + 1) * WINDOWS_PER_ROW, blocks.size())), width));
    }

    private static List<String> windowLines(String title, WindowPatternCard card) {
        if (card == null) return List.of(title + "Vetrata non ancora scelta");
        Cell[][] matrix = card.getMatrix();
        int columns = matrix[0].length;
        String border = "   " + "+----".repeat(columns) + "+";

        List<String> lines = new ArrayList<>();
        lines.add(title + card.getName() + ", difficoltà " + card.getDifficulty());
        lines.add(" " + join(columns, "", i -> "    " + (i + 1)));
        lines.add(border);
        for (int row = 0; row < matrix.length; row++) {
            Cell[] cells = matrix[row];
            lines.add(" " + (row + 1) + " |" + join(columns, "|", i -> " " + cell(cells[i]) + " ") + "|");
            lines.add(border);
        }
        return lines;
    }

    /**
     * @return the content of the cell, always two characters wide.
     */
    private static String cell(Cell cell) {
        if (cell.getDice() != null) return dice(cell.getDice());
        DiceColor color = cell.getColorRestriction();
        if (color != null) return paint(ansiColor(color), "." + letter(color));
        return cell.getValueRestriction() == 0 ? "  " : "." + cell.getValueRestriction();
    }

    private static String sideBySide(List<List<String>> blocks, int width) {
        int height = blocks.stream().mapToInt(List::size).max().orElse(0);
        return join(height, "\n", line -> blocks.stream()
                .map(block -> pad(line < block.size() ? block.get(line) : "", width))
                .collect(Collectors.joining(WINDOW_GAP)).stripTrailing());
    }

    private static String pad(String text, int width) {
        return text + " ".repeat(Math.max(0, width - visibleLength(text)));
    }

    private static int visibleLength(String text) {
        return text.replaceAll(ESCAPE_CODES, "").length();
    }

    //--------------------------
    //  CARDS
    //--------------------------

    static String objectives(CliGame game) {
        return title("Obiettivo segreto") + "\n" + privateCard(game.privateCard) + "\n"
                + title("Obiettivi pubblici") + "\n"
                + join(game.publicCards.length, "\n", i -> publicCard(game.publicCards[i]));
    }

    static String toolCards(ToolCard[] cards) {
        return title("Carte strumento") + "\n" + join(cards.length, "\n", i -> toolCard(i + 1, cards[i]));
    }

    private static String privateCard(ObjectivePrivateCard card) {
        return card == null ? "Non ancora assegnato" : card.getName() + ": " + oneLine(card.getDescription());
    }

    private static String publicCard(ObjectivePublicCard card) {
        return card.getName() + ": " + oneLine(card.getDescription());
    }

    private static String toolCard(int number, ToolCard card) {
        return number + ") " + card.getName() + ", costo " + card.getFavorToken() + "\n   "
                + card.getDescription().strip().replaceAll(" +", " ").replaceAll("\\s*\n\\s*", "\n   ");
    }

    private static String oneLine(String description) {
        return description.strip().replaceAll("\\s*\n\\s*", ". ").replaceAll("\\s+", " ");
    }

    //--------------------------
    //  GAME
    //--------------------------

    static String gameStarted(CliGame game) {
        return success("La partita comincia. Giocatori: " + String.join(", ", game.names));
    }

    static String turn(CliGame game) {
        String points = game.points == null ? "" : "   Punti: " + game.points;
        return title("Tocca a te: round " + (game.round + 1) + ", turno " + game.turn + ", " + game.secondsLeft() + " secondi rimasti") + "\n"
                + window("", game.myWindow()) + "\n"
                + LEGEND + "\n"
                + "Riserva:  " + diceList(game.dicePool) + "\n"
                + "Dadi in mano: " + hand(game.myHand())
                + "   Segnalini: " + game.tokens.getOrDefault(game.myIndex, 0) + points;
    }

    static String guide() {
        return title("Come si gioca") + """

                Riempi la tua vetrata di dadi: dopo 10 round vince chi ha più punti.
                In ogni round giochi due volte, dal primo giocatore all'ultimo e poi al contrario.
                Nel tuo turno puoi piazzare un dado della riserva, usare una carta strumento, fare tutte e due
                le cose o passare.

                Dove va un dado
                - Il primo va sul bordo. Ogni altro deve toccarne uno già piazzato, anche in diagonale.
                - Una casella con un colore o un valore accetta solo quello.
                - Fianco a fianco mai due dadi con lo stesso colore o lo stesso valore.

                Carte strumento: la prima volta costano 1 segnalino, poi 2.

                Punti: gli obiettivi, più 1 per ogni segnalino rimasto, meno 1 per ogni casella vuota.
                L'obiettivo segreto somma i valori dei tuoi dadi di un colore o, in 5 e in 6, di certe caselle.
                """ + UIInterface.TIE_RULE;
    }

    static String turnMenu() {
        return """

                1 - Piazza un dado
                2 - Usa una carta strumento
                3 - Termina il turno
                4 - Guarda gli obiettivi
                5 - Guarda le vetrate degli avversari
                6 - Guarda il tracciato dei round
                7 - Guarda le carte strumento
                8 - Come si gioca
                9 - Annulla l'ultima mossa
                10 - Metti in pausa la partita
                Che cosa vuoi fare?\s""";
    }

    /**
     * @param dice the die that is now in the cell, null if it was taken away.
     */
    static String opponentMove(CliGame game, int player, int row, int column, Dice dice) {
        String position = "riga " + (row + 1) + ", colonna " + (column + 1);
        String move = dice == null ? " ha tolto il dado da " : " ha piazzato " + dice(dice) + " in ";
        return window(game.name(player) + move + position + "\n", game.windows.get(player));
    }

    /**
     * @param players      one line for each player, the winner first: index of the player, partial points, total.
     * @param descriptions what each column of players is.
     */
    static String ranking(CliGame game, int[][] players, IntFunction<String> descriptions) {
        if (players.length == 0) return "";
        int columns = players[0].length;
        int labelWidth = IntStream.range(1, columns).map(i -> descriptions.apply(i).length()).max().orElse(0);

        StringBuilder text = new StringBuilder(title("Classifica finale") + "\n");
        boolean many = players.length > SMALL_GAME;
        int perBlock = many ? PLAYERS_PER_BLOCK : players.length;
        int width = many ? LONG_NAME_WIDTH : PLAYER_WIDTH;
        for (int first = 0; first < players.length; first += perBlock) {
            int from = first;
            int shown = Math.min(perBlock, players.length - first);
            if (first > 0) text.append("\n");
            text.append(rankingRow("", labelWidth, width, shown, i -> (from + i + 1) + "° " + game.name(players[from + i][0])));
            for (int info = 1; info < columns; info++) {
                int column = info;
                text.append(rankingRow(descriptions.apply(info), labelWidth, width, shown, i -> "" + players[from + i][column]));
            }
        }
        text.append(UIInterface.TIE_RULE).append("\n");
        boolean won = players[0][0] == game.myIndex;
        return text + (won ? success("Hai vinto!") : "Ha vinto " + game.name(players[0][0]) + ".");
    }

    private static String rankingRow(String label, int labelWidth, int width, int players, IntFunction<String> value) {
        return pad(label, labelWidth) + join(players, "", i -> String.format("%" + width + "s", value.apply(i)))
                + "\n";
    }

    //--------------------------
    //  COLORS
    //--------------------------

    private static String paint(Terminal.Color color, String text) {
        return Terminal.paint(color, text);
    }

    private static char letter(DiceColor color) {
        return switch (color) {
            case RED -> 'R';
            case YELLOW -> 'G';
            case GREEN -> 'V';
            case BLUE -> 'B';
            case PURPLE -> 'P';
        };
    }

    private static Terminal.Color ansiColor(DiceColor color) {
        return switch (color) {
            case RED -> RED;
            case YELLOW -> YELLOW;
            case GREEN -> GREEN;
            case BLUE -> BLUE;
            case PURPLE -> MAGENTA;
        };
    }

    private static String join(int size, String separator, IntFunction<String> item) {
        return IntStream.range(0, size).mapToObj(item).collect(Collectors.joining(separator));
    }
}
