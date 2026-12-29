package it.polimi.se2018.view.cli;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.NoSuchElementException;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import static org.junit.jupiter.api.Assertions.*;

@Timeout(10)
class TestCliParser {
    private final ByteArrayOutputStream printed = new ByteArrayOutputStream();

    private CliParser parserOf(String input) {
        return new CliParser(linesOf(input), out());
    }

    private static InputLines linesOf(String input) {
        return new InputLines(new ByteArrayInputStream(input.getBytes(StandardCharsets.UTF_8)));
    }

    private PrintStream out() {
        return new PrintStream(printed, true, StandardCharsets.UTF_8);
    }

    @Test
    void asksAgainUntilTheNumberIsValid() {
        assertEquals(3, parserOf("9\n-1\nabc\n\n99999999999\n 3 \n").parseInt(4));
        assertEquals(5, printed.toString(StandardCharsets.UTF_8).split("un numero da 0 a 4", -1).length - 1);
    }

    @Test
    void readsLinesInOrderAlsoFromDifferentParsers() {
        InputLines lines = linesOf("1\n2\n3\n");
        assertEquals(1, new CliParser(lines, out()).parseInt(9));
        assertEquals(2, new CliParser(lines, out()).parseInt(9));
        assertEquals(3, new CliParser(lines, out()).parseInt(9));
    }

    @Test
    void endOfInputStopsEveryRead() {
        CliParser parser = parserOf("abc\n");
        assertThrows(NoSuchElementException.class, () -> parser.parseInt(1));
        assertThrows(NoSuchElementException.class, parser::parseIp);
        parser.discardTyped();
        assertThrows(NoSuchElementException.class, parser::parseNickname);
    }

    @ParameterizedTest
    @ValueSource(strings = {"localhost", "192.168.1.206", "10.0.0.249", "255.255.255.255", "casa.local", "0"})
    void acceptsAddresses(String address) {
        assertEquals(address, parserOf(address + "\n").parseIp());
    }

    @ParameterizedTest
    @ValueSource(strings = {"256.1.1.1", "1.2.3", "1.2.3.4.5", "due parole", "1.2.3.x"})
    void refusesWrongAddresses(String address) {
        assertEquals("ok", parserOf(address + "\nok\n").parseIp());
    }

    @Test
    void emptyAddressIsTheDefaultOne() {
        assertEquals("0", parserOf("\n").parseIp());
    }

    @Test
    void nicknameFollowsTheRulesOfTheServer() {
        assertEquals("Nicolò B.", parserOf("a[b]\nun nome davvero troppo lungo\nNicolò B.\n").parseNickname());
        assertEquals("", parserOf("\n").parseNickname());
    }

    @Test
    void portIsInRange() {
        assertEquals(33000, parserOf("80\n70000\n33000\n").parsePort(1024));
    }

    @Test
    void cancelledReadDoesNotStealTheNextLine() throws Exception {
        try (PipedOutputStream keyboard = new PipedOutputStream()) {
            CliParser parser = new CliParser(new InputLines(new PipedInputStream(keyboard)), out());
            CompletableFuture<Integer> expired = new CompletableFuture<>();
            Thread turn = new Thread(() -> expired.completeAsync(() -> parser.parseInt(9), Runnable::run));
            turn.start();
            turn.interrupt();
            ExecutionException failure = assertThrows(ExecutionException.class, expired::get);
            assertInstanceOf(CancellationException.class, failure.getCause());

            type(keyboard, "5\n");
            assertEquals(5, parser.parseInt(9));
        }
    }

    private static void type(PipedOutputStream keyboard, String text) throws IOException {
        keyboard.write(text.getBytes(StandardCharsets.UTF_8));
        keyboard.flush();
    }
}
