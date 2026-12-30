package it.polimi.se2018.controller;

import it.polimi.se2018.list_event.event_received_by_server.event_for_game.event_controller.ControllerEnough;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_controller.request_input.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.UpdateInitialWindowPatternCard;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.UpdateStatPodium;
import it.polimi.se2018.model.GameBoard;
import it.polimi.se2018.model.TableText;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Games for 2 to 4 players must stay the same, seed by seed: cards, dice and points. The sums were taken before the
 * games for 5 and 6 players were added: change them only when the rules of the small games change on purpose.
 */
class SameGamesTest {
    private static final int SEEDS = 40;

    @Test
    void gamesUpToFourPlayersDoNotChange() throws NoSuchAlgorithmException {
        assertEquals("84802356097d147cb117085839a016f93fb04f7e836421aa638e6ae61671b2a3", sumOfGames(2), "2 players");
        assertEquals("5b172ad04d43c3f415e1cdbdd2c8a1a7598b4731683da44b43b4ba18c7935bb7", sumOfGames(3), "3 players");
        assertEquals("7abbe4f5283a3bb3910de05498eaeefdc56fda223948b4800d99b4c11f81738e", sumOfGames(4), "4 players");
    }

    private static String sumOfGames(int players) throws NoSuchAlgorithmException {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        for (int seed = 0; seed < SEEDS; seed++)
            digest.update(game(players, seed).getBytes(StandardCharsets.UTF_8));
        return HexFormat.of().formatHex(digest.digest());
    }

    private static String game(int players, long seed) {
        Table table = new Table(players, seed);
        GameBoard board = table.board;
        Random random = new Random(seed * 31 + players);
        StringBuilder story = new StringBuilder();
        for (int i = 0; i < players; i++) {
            story.append(board.getPlayer(i).getPrivateObject().getName());
            table.received.get(i).stream().filter(UpdateInitialWindowPatternCard.class::isInstance)
                    .map(UpdateInitialWindowPatternCard.class::cast).flatMap(event -> Arrays.stream(event.getInitialWindowPatternCard()))
                    .forEach(window -> story.append(window.getName()));
        }
        Arrays.stream(board.getToolCard()).forEach(card -> story.append(card.getName()));
        Arrays.stream(board.getObjectivePublicCard()).forEach(card -> story.append(card.getName()));
        for (int i = 0; i < players; i++) table.chooseWindow(i, random.nextInt(4));
        for (int steps = 0; table.endings == 0; steps++) {
            assertTrue(steps < 20_000, "the game never ends");
            step(table, random);
            story.append('\n').append(TableText.of(board));
        }
        table.received.getFirst().stream().filter(UpdateStatPodium.class::isInstance).map(UpdateStatPodium.class::cast)
                .forEach(podium -> story.append(Arrays.deepToString(podium.getSortedPlayer())));
        return story.toString();
    }

    private static void step(Table table, Random random) {
        int player = table.current();
        EventClient request = table.last(player);
        int choice = random.nextInt(100);
        if (choice < 4) table.endTurn(player);
        else if (choice < 8) table.interrupt(player);
        else if (request instanceof SelectCellOfWindow cells) {
            boolean[][] free = cells.getCells();
            int start = random.nextInt(20);
            for (int i = 0; i < 20; i++) {
                int cell = (start + i) % 20;
                if (free[cell / 5][cell % 5]) {
                    table.answer(player, cell / 5, cell % 5);
                    return;
                }
            }
            table.interrupt(player);
        } else if (request instanceof SelectDiceFromDraftPool) table.answer(player, random.nextInt(9));
        else if (request instanceof SelectDiceFromRoundTrack) table.answer(player, random.nextInt(10), random.nextInt(4));
        else if (request instanceof SelectIncrementOrDecreaseDice) table.answer(player, random.nextBoolean() ? 1 : -1);
        else if (request instanceof SelectValueDice) table.answer(player, random.nextInt(1, 7));
        else if (request instanceof SelectToolCard) table.useTool(player, random.nextInt(3));
        else if (choice < 50) table.takeDie(player, random.nextInt(9));
        else if (choice < 80) table.useTool(player, random.nextInt(3));
        else if (choice < 90) table.send(player, new ControllerEnough());
        else table.endTurn(player);
    }
}
