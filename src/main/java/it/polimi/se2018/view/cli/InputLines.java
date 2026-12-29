package it.polimi.se2018.view.cli;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.NoSuchElementException;
import java.util.Optional;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;

/**
 * The lines typed by the user. A single thread reads the input and fills a queue: who waits for a line can be
 * interrupted, and no abandoned reader is left behind to steal the next one.
 */
class InputLines {

    /** Marks the end of the input, it never leaves the queue. */
    private static final Optional<String> END = Optional.empty();

    private final BlockingQueue<Optional<String>> lines = new LinkedBlockingQueue<>();

    InputLines(InputStream input) {
        Thread reader = new Thread(() -> read(input), "Input reader");
        reader.setDaemon(true);
        reader.start();
    }

    /**
     * @return the lines of the standard input, shared by all the program.
     */
    static InputLines standard() {
        return Standard.LINES;
    }

    /**
     * Waits for the next line.
     *
     * @throws EndOfInputException  if there are no more lines, this time and all the next ones.
     * @throws InterruptedException if the thread is interrupted while it waits.
     */
    String next() throws InterruptedException {
        Optional<String> line = lines.take();
        if (line.isEmpty()) lines.add(END);
        return line.orElseThrow(EndOfInputException::new);
    }

    /**
     * Forgets the lines typed before now.
     */
    void discard() {
        Optional<String> line = lines.poll();
        while (line != null && line.isPresent()) line = lines.poll();
        if (line != null) lines.add(END);
    }

    private void read(InputStream input) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(input));
            for (String line = reader.readLine(); line != null; line = reader.readLine()) lines.add(Optional.of(line));
        } catch (IOException ex) {
            // an input that cannot be read is an input that is over
        } finally {
            lines.add(END);
        }
    }

    /** Created only when someone reads the standard input. */
    private static class Standard {
        private static final InputLines LINES = new InputLines(System.in);
    }

    static class EndOfInputException extends NoSuchElementException {
        EndOfInputException() {
            super("The input is over");
        }
    }
}
