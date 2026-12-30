package it.polimi.se2018.model.card.window_pattern_card;

import it.polimi.se2018.exception.gameboard_exception.cell_exception.*;
import it.polimi.se2018.exception.gameboard_exception.window_exception.*;
import it.polimi.se2018.model.dice.DiceColor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import static it.polimi.se2018.model.Windows.*;
import static org.junit.jupiter.api.Assertions.*;

class WindowPatternCardTest {

    @Test
    void firstDieGoesOnTheEdge() throws WindowRestriction {
        WindowPatternCard window = empty();
        assertThrows(RestrictionAdjacentFirstDiceViolatedException.class, () -> window.insertDice(1, 2, dice("B1")));
        assertThrows(RestrictionAdjacentFirstDiceViolatedException.class, () -> window.insertDice(2, 3, dice("B1")));
        window.insertDice(2, 4, dice("B1"));
        assertEquals(1, window.getNumberOfCellWithDice());
        assertEquals(19, window.getNumberOfEmptyCell());
    }

    @Test
    void nextDiceTouchAnotherOne() throws WindowRestriction {
        WindowPatternCard window = empty();
        window.insertDice(0, 0, dice("B1"));
        assertThrows(RestrictionAdjacentViolatedException.class, () -> window.insertDice(0, 2, dice("R2")));
        window.insertDice(1, 1, dice("B1"));
        assertThrows(RestrictionAntiAdjacentViolatedException.class,
                () -> window.insertDice(2, 2, dice("R2"), false, true, true));
        window.insertDice(3, 4, dice("R2"), false, true, true);
    }

    @Test
    void sameColorOrValueNeverTouchOrthogonally() throws WindowRestriction {
        WindowPatternCard window = empty();
        window.insertDice(0, 0, dice("B1"));
        assertThrows(RestrictionColorViolatedException.class, () -> window.insertDice(0, 1, dice("B2")));
        assertThrows(RestrictionValueViolatedException.class, () -> window.insertDice(1, 0, dice("R1")));
        // the tools that ignore a restriction ignore only the one of the cell
        assertThrows(RestrictionColorViolatedException.class,
                () -> window.insertDice(0, 1, dice("B2"), true, false, true));
        assertThrows(RestrictionValueViolatedException.class,
                () -> window.insertDice(0, 1, dice("R1"), true, true, false));
    }

    @Test
    void cellAsksForColorOrValue() throws WindowRestriction {
        Cell[][] cells = empty().getMatrix();
        cells[0][0] = new Cell(null, 5, null);
        cells[0][1] = new Cell(null, 0, DiceColor.GREEN);
        WindowPatternCard window = new WindowPatternCard("test", 3, cells);
        assertThrows(RestrictionCellValueViolatedException.class, () -> window.insertDice(0, 0, dice("R4")));
        assertThrows(RestrictionCellColorViolatedException.class, () -> window.insertDice(0, 1, dice("R4")));
        window.insertDice(0, 0, dice("R4"), true, true, false);
        window.insertDice(0, 1, dice("Y3"), true, false, true);
        assertThrows(RestrictionCellOccupiedException.class, () -> window.insertDice(0, 0, dice("R5")));
    }

    @Test
    void wrongPositionsAreRefused() {
        WindowPatternCard window = empty();
        assertThrows(IndexRowOutOfWindowException.class, () -> window.insertDice(4, 0, dice("R4")));
        assertThrows(IndexRowOutOfWindowException.class, () -> window.removeDice(-1, 0));
        assertThrows(IndexColumnOutOfWindowException.class, () -> window.insertDice(0, 5, dice("R4")));
        assertThrows(IndexColumnOutOfWindowException.class, () -> window.removeDice(0, -1));
        assertThrows(NoDiceInThisCell.class, () -> window.removeDice(0, 0));
    }

    @Test
    void copyIsIndependent() throws WindowRestriction {
        WindowPatternCard window = full();
        WindowPatternCard copy = window.copy();
        window.removeDice(0, 0);
        assertEquals(20, copy.getNumberOfCellWithDice());
    }

    @Test
    void everyCardOfTheGameIsRead() {
        List<WindowPatternCard> cards = new WindowPatternCardLoader().loadCards();
        assertEquals(24, cards.size());
        assertEquals(24, cards.stream().map(WindowPatternCard::getName).distinct().count());
        for (WindowPatternCard card : cards) assertTrue(card.getDifficulty() >= 3 && card.getDifficulty() <= 6);
        WindowPatternCard faro = cards.stream().filter(card -> card.getName().equals("Faro")).findFirst().orElseThrow();
        assertEquals(5, faro.getCell(1, 0).getValueRestriction());
        assertEquals(DiceColor.PURPLE, faro.getCell(0, 1).getColorRestriction());
        assertEquals(0, faro.getCell(0, 1).getValueRestriction());
    }

    @Test
    void theCardsOfTheLargeGameAreOtherTwelve() {
        WindowPatternCardLoader loader = new WindowPatternCardLoader();
        List<WindowPatternCard> extra = loader.loadLargeGameCards();
        assertEquals(12, extra.size());
        assertEquals(36, Stream.concat(loader.loadCards().stream(), extra.stream()).map(WindowPatternCard::getName).distinct().count());
        for (WindowPatternCard card : extra) assertTrue(card.getDifficulty() >= 3 && card.getDifficulty() <= 6);
        assertEquals(36, WindowPatternCardLoader.files().size());
    }

    @Test
    void aWrongCustomCardIsSkipped(@TempDir Path folder) throws IOException {
        String row = "[\"false\",\"1\",\"Red\",\"false\",\"false\"]";
        Files.writeString(folder.resolve("mine.json"), "{\"name\":\"Mine\",\"difficult\":3,\"board\":["
                + String.join(",", row, row, row, row) + "]}");
        Files.writeString(folder.resolve("notes.txt"), "not a card");
        List<WindowPatternCard> cards = new CustomWindows().loadCards(folder);
        assertEquals("Mine", cards.getFirst().getName());
        assertEquals(1, cards.size());

        Files.writeString(folder.resolve("short.json"), "{\"name\":\"Short\",\"difficult\":3,\"board\":[" + row + "]}");
        Files.writeString(folder.resolve("empty.json"), "{}");
        Files.writeString(folder.resolve("broken.json"), "[");
        assertEquals(1, new CustomWindows().loadCards(folder).size());
        assertTrue(new CustomWindows().loadCards(folder.resolve("missing")).isEmpty());
    }
}
