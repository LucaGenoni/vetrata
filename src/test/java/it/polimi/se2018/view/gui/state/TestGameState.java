package it.polimi.se2018.view.gui.state;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionDuringGame;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.notify_connection.UpdatePlayerConnectionSetUp;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.UpdateInitDimRound;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.UpdateNamePlayers;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.*;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.dice.DiceStack;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class TestGameState {

    private final GameState state = new GameState();

    @BeforeEach
    void names() {
        state.setMe(1);
        state.visit(new UpdateNamePlayers(new String[]{"Ada", "Bea"}));
    }

    @Test
    void updatesBeforeTheNamesAreKept() {
        GameState late = new GameState();
        late.visit(new UpdateSinglePlayerToken(1, 4));
        late.visit(new UpdatePlayerConnectionDuringGame("Ada", false));
        late.visit(new UpdateSingleTurnRoundTrack(2, new DiceStack()));
        late.visit(new UpdateSingleToolCardCost(0, 2));
        late.visit(new UpdateSingleCell(0, 1, 1, null, 0, DiceColor.RED));
        late.visit(new UpdateNamePlayers(new String[]{"Ada", "Bea"}));

        assertEquals(4, late.getPlayers().get(1).tokens());
        assertEquals("Bea", late.getPlayers().get(1).name());
        assertFalse(late.isOnline(0));
        assertTrue(late.isOnline(1));
        assertEquals(3, late.getRoundTrack().size());
    }

    @Test
    void whoHasTheSamePublicPointsHasTheSamePlace() {
        GameState table = new GameState();
        table.visit(new UpdateNamePlayers(new String[]{"Ada", "Bea", "Carla", "Dora"}));
        table.visit(new UpdatePublicPoint(0, -3, new int[0][][]));
        table.visit(new UpdatePublicPoint(1, 5, new int[0][][]));
        table.visit(new UpdatePublicPoint(2, 5, new int[0][][]));
        table.visit(new UpdatePublicPoint(3, 9, new int[0][][]));
        assertEquals(List.of(4, 2, 2, 1), IntStream.range(0, 4).mapToObj(table::getPosition).toList());
    }

    @Test
    void theTurnOpensTheBoardEvenWithoutTheEndOfTheSetUp() {
        assertFalse(state.isStarted());
        state.waitFor(0);
        assertTrue(state.isStarted());
        assertEquals("Tocca a Ada", state.getPrompt());
        assertTrue(state.isPlaying(0));
        assertFalse(state.isPlaying(1));
    }

    @Test
    void theEndOfTheTimeClosesTheRequestAndTheWarningStays() {
        state.startMyTurn();
        state.ask(Request.VALUE);
        state.timeOver();
        assertEquals(Request.NONE, state.getRequest());
        assertFalse(state.isMyTurn());

        state.waitFor(0);
        assertEquals(Notice.Kind.WARNING, state.getNotice().kind());
    }

    @Test
    void anErrorIsForgottenWhenTheTurnChanges() {
        state.startMyTurn();
        state.rejected("no", true);
        assertEquals("No", state.getNotice().text());
        state.waitFor(0);
        assertTrue(state.getNotice().text().isEmpty());
    }

    @Test
    void aRejectedMoveGoesBackToTheMovesOnlyIfTheServerSaysSo() {
        state.startMyTurn();
        state.ask(Request.CELL);
        state.rejected(null, false);
        assertEquals(Request.CELL, state.getRequest());
        assertFalse(state.getNotice().text().isEmpty());

        state.rejected("no", true);
        assertEquals(Request.MOVE, state.getRequest());
    }

    @Test
    void outOfTheTurnThereAreNoMoves() {
        state.waitFor(0);
        state.rejected("Non è il tuo turno", true);
        assertEquals(Request.NONE, state.getRequest());
    }

    @Test
    void whoIsMissingIsWaitedForOnlyInTheirTurn() {
        state.visit(new UpdatePlayerConnectionDuringGame("Ada", false));
        state.startMyTurn();
        assertFalse(state.getPrompt().contains("Ada"));
        state.waitFor(0);
        assertEquals("Si aspetta il rientro di Ada.", state.getPrompt());
        state.visit(new UpdatePlayerConnectionDuringGame("Ada", true));
        assertEquals("Tocca a Ada", state.getPrompt());
    }

    @Test
    void thePointsOfADieAreExplained() {
        state.startMyTurn();
        state.askCell(new boolean[][]{{true, true, false}}, new int[][][]{{{0, 0, 0, 0, -1, 1}, {0, 5, 2, 0, -1, 8}, null}});
        assertEquals(1, state.getGain(0, 0).total());
        assertNull(state.getGain(0, 2));
        assertEquals(8, state.getBestGain().total());
        assertEquals(List.of(2, 5), state.getBestGain().objectives());
        assertEquals("+1 per la casella riempita.", state.explain(state.getGain(0, 0)));
        state.answered();
        assertNull(state.getBestGain());
    }

    @Test
    void theLobbyListsEachPlayerOnce() {
        state.visit(new UpdatePlayerConnectionSetUp("Ada", true));
        state.visit(new UpdatePlayerConnectionSetUp("Ada", true));
        state.visit(new UpdatePlayerConnectionSetUp("Bea", true));
        state.visit(new UpdatePlayerConnectionSetUp("Ada", false));
        assertEquals(List.of("Bea"), state.getLobby());
    }

    @Test
    void theFirstRoundIsTheNumberOne() {
        state.visit(new UpdateInitDimRound(new DiceStack[10]));
        state.visit(new UpdateInfoCurrentTurn(0, 3));
        assertEquals(1, state.getRound());
        assertEquals(10, state.getNumberOfRounds());
        assertEquals(3, state.getTurn());
        assertEquals(4, state.getNumberOfTurns());
    }

    @Test
    void thePodiumEndsTheGame() {
        state.startMyTurn();
        state.visit(new UpdateStatPodium(new int[][]{{1, 7, 30}, {0, 5, 20}}, new String[]{"Giocatore", "Privato", "Totale"},
                new ObjectivePrivateCard[]{new ObjectivePrivateCard(DiceColor.RED), new ObjectivePrivateCard(DiceColor.BLUE)}, new int[2][0]));
        assertEquals("Dadi blu", state.getPlayers().get(1).secret().name());
        assertTrue(state.isEnded());
        assertFalse(state.isMyTurn());
        assertEquals(List.of("Privato", "Totale"), state.getPodium().labels());
        assertEquals(new Podium.Line(1, List.of(7, 30)), state.getPodium().lines().getFirst());
    }
}
