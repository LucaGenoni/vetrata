package it.polimi.se2018.view.cli;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.network.ConnectionSettings;
import it.polimi.se2018.network.discovery.FoundServer;
import it.polimi.se2018.network.server.LocalServer;
import it.polimi.se2018.network.server.room.RoomSettings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Two terminals and a true server, until the ranking.
 */
class CliFullGameTest {
    private static final Duration NEVER = Duration.ofHours(1);

    private static class Terminal {
        private final ByteArrayOutputStream printed = new ByteArrayOutputStream();
        private final PipedOutputStream keyboard = new PipedOutputStream();
        private final Map<String, String> answers = new LinkedHashMap<>();
        private final StringBuilder all = new StringBuilder();

        Terminal(String name, FoundServer server) throws IOException {
            answers.put("Scegli il server", "1");
            answers.put("Il tuo nome", name);
            answers.put("Scegli la tua vetrata", "1");
            answers.put("Che cosa vuoi fare?", "3");
            PrintStream out = new PrintStream(printed, true, StandardCharsets.UTF_8);
            CliController view = new CliController(new CliParser(new InputLines(new PipedInputStream(keyboard)), out), out, () -> {
            }, () -> List.of(server));
            view.begin();
        }

        void answer() throws IOException {
            String text = printed.toString(StandardCharsets.UTF_8);
            for (Map.Entry<String, String> answer : answers.entrySet()) {
                if (!text.contains(answer.getKey())) continue;
                all.append(text);
                printed.reset();
                keyboard.write((answer.getValue() + "\n").getBytes(StandardCharsets.UTF_8));
                keyboard.flush();
                return;
            }
        }

        boolean shows(String text) {
            return printed.toString(StandardCharsets.UTF_8).contains(text) || all.indexOf(text) >= 0;
        }
    }

    @Test
    @Timeout(60)
    void aGameIsVerifiedAtTheEnd() throws Exception {
        LocalServer server = LocalServer.start(new ConnectionSettings("localhost", "", 0, 0, 0, 0, 50),
                new RoomSettings(2, NEVER, new GameTimes(NEVER, NEVER)));
        try {
            FoundServer found = new FoundServer(InetAddress.getLoopbackAddress(), "PC", server.getSocketPort(), 0, 0);
            List<Terminal> terminals = List.of(new Terminal("Ada", found), new Terminal("Bea", found));
            while (!terminals.stream().allMatch(terminal -> terminal.shows("Partita verificata"))) {
                for (Terminal terminal : terminals) {
                    terminal.answer();
                    assertFalse(terminal.shows("non torna"));
                }
                Thread.sleep(5);
            }
            assertTrue(terminals.getFirst().shows("Classifica finale"));
        } finally {
            server.close();
        }
    }
}
