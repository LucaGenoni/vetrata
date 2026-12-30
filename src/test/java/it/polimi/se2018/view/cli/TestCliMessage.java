package it.polimi.se2018.view.cli;

import it.polimi.se2018.model.card.Deck;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCards;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.dice.DiceStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class TestCliMessage {
    private final CliGame game = new CliGame();

    @BeforeEach
    void setUp() throws Exception {
        game.names = new String[]{"anna", "luca"};
        game.windows.put(0, window());
        game.privateCard = new ObjectivePrivateCard(DiceColor.BLUE);
        game.publicCards = new ObjectivePublicCard[]{ObjectivePublicCards.all().get(6)};
    }

    static WindowPatternCard window() throws Exception {
        Cell[][] cells = new Cell[4][5];
        for (Cell[] row : cells) for (int i = 0; i < row.length; i++) row[i] = new Cell();
        cells[0][0].setDice(dice(DiceColor.RED, 4));
        cells[0][1] = new Cell(null, 0, DiceColor.PURPLE);
        cells[3][4] = new Cell(null, 6, null);
        return new WindowPatternCard("Prova", 3, cells);
    }

    static Dice dice(DiceColor color, int value) throws Exception {
        return new Dice(color, value);
    }

    private static DiceStack stack(Dice... dice) {
        DiceStack stack = new DiceStack();
        stack.addAll(List.of(dice));
        return stack;
    }

    private static String plain(String text) {
        return text.replaceAll("\u001B\\[[0-9;]*m", "");
    }

    @Test
    void windowIsAligned() {
        String expected = """
                Prova, difficoltà 3
                     1    2    3    4    5
                   +----+----+----+----+----+
                 1 | 4R | .P |    |    |    |
                   +----+----+----+----+----+
                 2 |    |    |    |    |    |
                   +----+----+----+----+----+
                 3 |    |    |    |    |    |
                   +----+----+----+----+----+
                 4 |    |    |    |    | .6 |
                   +----+----+----+----+----+""";
        assertEquals(expected, plain(CliMessage.window("", game.myWindow())));
    }

    @Test
    void windowsToChooseFitTheScreen() throws Exception {
        String text = plain(CliMessage.windowsToChoose(new WindowPatternCard[]{window(), window(), window()}));
        assertTrue(text.lines().allMatch(line -> line.length() <= 80));
        assertTrue(text.startsWith("1) Prova, difficoltà 3") && text.contains("2) Prova") && text.contains("3) Prova"));
    }

    @Test
    void diceAreNumberedFromOneWithTheirLetter() throws Exception {
        assertEquals("1) 1Y   2) 6G", plain(CliMessage.diceList(stack(dice(DiceColor.YELLOW, 1), dice(DiceColor.GREEN, 6)))));
        assertEquals("nessun dado", CliMessage.diceList(new DiceStack()));
        assertEquals("nessun dado", CliMessage.diceList(null));
    }

    @Test
    void roundTrackShowsOnlyTheRoundsPlayed() throws Exception {
        game.roundTrack = new DiceStack[10];
        assertEquals("Il tracciato dei round è ancora vuoto.", CliMessage.roundTrack(game));
        game.roundTrack[0] = stack(dice(DiceColor.BLUE, 2));
        game.roundTrack[1] = stack();
        assertEquals("Round  1:  1) 2B\nRound  2:  nessun dado", plain(CliMessage.roundTrack(game)));
    }

    @Test
    void turnWorksAlsoWhenNothingHasArrivedYet() {
        assertTrue(plain(CliMessage.turn(new CliGame())).contains("Vetrata non ancora scelta"));
        assertTrue(plain(CliMessage.objectives(new CliGame())).contains("Non ancora assegnato"));
        assertEquals("", CliMessage.opponents(new CliGame()));
    }

    @Test
    void turnShowsRoundDiceAndTokens() throws Exception {
        game.round = 2;
        game.turn = 3;
        game.tokens.put(0, 5);
        game.hands.put(0, stack(dice(DiceColor.RED, 3)));
        String text = plain(CliMessage.turn(game));
        assertTrue(text.contains("round 3, turno 3"));
        assertTrue(text.contains("Dadi in mano: 3R   Segnalini: 5"));
    }

    @Test
    void opponentsDoNotIncludeThePlayer() throws Exception {
        game.windows.put(1, window());
        String text = plain(CliMessage.opponents(game));
        assertTrue(text.contains("luca"));
        assertFalse(text.contains("anna"));
    }

    @Test
    void moveUsesPositionsFromOne() throws Exception {
        assertTrue(plain(CliMessage.opponentMove(game, 1, 0, 4, dice(DiceColor.BLUE, 6)))
                .startsWith("luca ha piazzato 6B in riga 1, colonna 5"));
        assertTrue(CliMessage.opponentMove(game, 1, 3, 0, null).startsWith("luca ha tolto il dado da riga 4, colonna 1"));
    }

    @Test
    void sixPlayersWithLongNamesFitEightyColumns() throws Exception {
        game.names = new String[]{"Massimiliano-Giorgio", "Maria Antonietta B.", "Alessandro Magnifico",
                "Wolfango Mommsenwww", "Annunziata Del Bosco", "Bartolomeo Quintaval"};
        for (int i = 0; i < 6; i++) {
            game.windows.put(i, window());
            game.publicPoints.put(i, -12);
        }
        int[][] ranking = new int[6][];
        for (int i = 0; i < 6; i++) ranking[i] = new int[]{i, 12, 30, 25, 18, 3, 11, 120};
        String[] descriptions = {"Giocatore", "Obiettivo segreto", "Colonne di valori diversi", "Coppie di 5 e 6",
                "Colori in diagonale", "Segnalini rimasti", "Caselle vuote", "Punti totali"};
        Dice[] dice = new Dice[13];
        for (int i = 0; i < dice.length; i++) dice[i] = dice(DiceColor.RED, 6);
        String opponents = plain(CliMessage.opponents(game));
        String table = plain(CliMessage.ranking(game, ranking, i -> descriptions[i])).split("A parità")[0];
        String pool = "Riserva:  " + plain(CliMessage.diceList(stack(dice)));
        for (String text : new String[]{opponents, table, pool})
            assertTrue(text.lines().allMatch(line -> line.length() <= 80), text);
        for (int i = 1; i < 6; i++) assertTrue(opponents.contains(game.names[i]), opponents);
        for (String name : game.names) assertTrue(table.contains(name), table);
        assertTrue(pool.contains("13) 6R"));
    }

    @Test
    void toolCardShowsNumberAndCost() {
        Deck deck = new Deck(new Random(1));
        ToolCard card = deck.drawToolCard();
        while (card.getId() != 9) card = deck.drawToolCard();
        assertTrue(plain(CliMessage.toolCards(new ToolCard[]{card}))
                .endsWith("""
                        1) Capriola, costo 1
                           Prendi un dado e giralo sottosopra: 1 diventa 6, 2 diventa 5, 3 diventa 4, e viceversa"""));
    }

    @Test
    void rankingIsATableWithTheWinnerFirst() {
        String[] descriptions = {"Giocatore", "Obiettivo segreto", "Punti Totali"};
        String text = plain(CliMessage.ranking(game, new int[][]{{1, 12, 30}, {0, 5, 9}}, i -> descriptions[i]));
        assertEquals("""
                --- Classifica finale ---
                                          1° luca         2° anna
                Obiettivo segreto              12               5
                Punti Totali                   30               9
                A parità di punti vince chi ne ha di più con l'obiettivo segreto, poi chi ha più segnalini rimasti, \
                poi chi ha cominciato più tardi l'ultimo round.
                Ha vinto luca.""", text);
        game.myIndex = 1;
        assertTrue(plain(CliMessage.ranking(game, new int[][]{{1, 12, 30}}, i -> descriptions[i])).endsWith("Hai vinto!"));
        assertEquals("", CliMessage.ranking(game, new int[0][], i -> ""));
    }
}
