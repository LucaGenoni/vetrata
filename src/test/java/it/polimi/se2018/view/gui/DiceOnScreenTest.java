package it.polimi.se2018.view.gui;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * Plays with the mouse as somebody undecided does, and counts the dice that are drawn: 5 for each round begun, wherever
 * they are.
 */
@Execution(ExecutionMode.SAME_THREAD)
class DiceOnScreenTest {
    private static final int DICE_IN_A_ROUND = 5;
    private static final int MOVES = Integer.getInteger("moves", 25);

    private final MemoryServer server = new MemoryServer();
    private final List<String> done = new ArrayList<>();

    @BeforeAll
    static void startToolkit() {
        assumeTrue(GuiDriver.startToolkit());
    }

    @AfterEach
    void closeServer() {
        server.close();
        GuiDriver.closeAll();
    }

    @ParameterizedTest
    @ValueSource(strings = {"Capriola", "Lima", "Fornace", "Baratto", "Cambio di vetro", "Doppio turno", "Restauro"})
    void everyDieIsDrawnOnce(String card) {
        Random random = new Random(card.hashCode());
        List<GuiDriver> players = new ArrayList<>();
        for (String name : List.of("Ada", "Bea")) {
            GuiDriver player = new GuiDriver(server);
            player.login(name);
            player.awaitText("Sala d'attesa");
            players.add(player);
        }
        server.startGame(MemoryServer.seedWith(card), "Ada", "Bea");
        players.forEach(player -> player.click(".card.selectable", 0));
        players.forEach(player -> player.awaitText("Riserva"));
        for (int move = 0; move < MOVES; move++) {
            GuiDriver current = players.get(0).hasButton("Passa il turno") ? players.get(0) : players.get(1);
            if (!current.hasButton("Passa il turno")) break;
            move(current, random);
            players.forEach(this::assertDice);
        }
    }

    private void move(GuiDriver player, Random random) {
        int choice = random.nextInt(100);
        if (choice < 25 && click(player, ".card.selectable", random)) return;
        if (choice < 40 && click(player, ".button.back", random)) return;
        if (choice < 45 && click(player, ".card.objective", random)) return;
        if (choice < 85 && (click(player, ".cell.selectable", random) || click(player, ".button.primary", random))) return;
        if (choice < 95 && click(player, ".die.selectable", random)) return;
        done.add("pass");
        player.press("Passa il turno");
    }

    private boolean click(GuiDriver player, String selector, Random random) {
        int count = player.count(selector);
        if (count == 0) return false;
        int index = random.nextInt(count);
        done.add(selector + " " + index);
        player.use(selector, index);
        return true;
    }

    private void assertDice(GuiDriver player) {
        long end = System.currentTimeMillis() + 3000;
        int drawn;
        int expected;
        do {
            expected = DICE_IN_A_ROUND * player.round();
            drawn = player.count(".die") - player.count(".picture .die");
        } while (drawn != expected && System.currentTimeMillis() < end);
        assertEquals(expected, drawn, () -> "After " + done.subList(Math.max(0, done.size() - 8), done.size()));
    }
}
