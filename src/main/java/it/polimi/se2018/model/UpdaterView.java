package it.polimi.se2018.model;

import it.polimi.se2018.controller.GameListener;
import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup.*;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game.*;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.ToolPrice;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.window_pattern_card.Cell;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceStack;

import java.util.Arrays;
import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;

/**
 * Observer of the game board: tells the players what changes. The events contain copies, because they can be delivered
 * while the game goes on.
 */
public class UpdaterView {
    private final GameBoard gameBoard;
    private final GameListener listener;

    public UpdaterView(GameBoard gameBoard, GameListener listener) {
        this.gameBoard = gameBoard;
        this.listener = listener;
    }

    private void send(int playerToNotify, EventClient event) {
        event.setPlayerId(playerToNotify);
        listener.sendEventToView(event);
    }

    private void sendToAll(Supplier<EventClient> event) {
        players().forEach(i -> send(i, event.get()));
    }

    private IntStream players() {
        return IntStream.range(0, gameBoard.getPlayer().length);
    }

    private static DiceStack copyOf(DiceStack dice) {
        return dice == null ? null : dice.copy();
    }

    // ---- beginning of the game

    /**
     * Sends to every player what is needed to choose the window.
     */
    public void updateInfoStart() {
        players().forEach(this::updateInfoStart);
    }

    private void updateInfoStart(int player) {
        send(player, new UpdateNamePlayers(
                Arrays.stream(gameBoard.getPlayer()).map(Player::getNickname).toArray(String[]::new)));
        send(player, new UpdateSinglePrivateObject(player, gameBoard.getPlayer(player).getPrivateObject()));
        send(player, new UpdateInitialWindowPatternCard(player, Arrays.stream(gameBoard.getPlayer(player).getThe4WindowPattern())
                .map(WindowPatternCard::copy).toArray(WindowPatternCard[]::new)));
        if (gameBoard.getRules().solo()) send(player, new UpdateSoloRules(
                Arrays.stream(gameBoard.getToolCard()).map(card -> ToolPrice.of(card.getId())).toArray(ToolPrice[]::new)));
        send(player, new UpdateAllToolCard(
                Arrays.stream(gameBoard.getToolCard()).map(ToolCard::copy).toArray(ToolCard[]::new)));
        send(player, new UpdateAllPublicObject(gameBoard.getObjectivePublicCard()));
        send(player, new UpdateInitDimRound(
                Arrays.stream(gameBoard.getRoundTrack()).map(UpdaterView::copyOf).toArray(DiceStack[]::new)));
    }

    /**
     * Sends the whole state of the game to a player that comes back.
     */
    public void updateInfoReLogin(int player) {
        updateInfoStart(player);
        players().filter(i -> gameBoard.getPlayer(i).getPlayerWindowPattern() != null).forEach(i -> {
            send(player, window(i));
            send(player, hand(i));
            send(player, token(i));
            send(player, publicPoints(i));
        });
        if (gameBoard.getPlayer(player).getPlayerWindowPattern() != null) sendPoints(player);
        if (gameBoard.isEveryWindowSet()) {
            send(player, pool());
            send(player, turn());
        }
    }

    // ---- during the game

    void updateDicePool() {
        sendToAll(this::pool);
    }

    void updateInfoCurrentTurn() {
        sendToAll(this::turn);
    }

    void updatePlayerHand(int playerChanged) {
        sendToAll(() -> hand(playerChanged));
    }

    void updatePlayerToken(int playerChanged) {
        sendToAll(() -> token(playerChanged));
        updatePoints(playerChanged);
    }

    void updateWindow(int playerChanged) {
        sendToAll(() -> window(playerChanged));
    }

    void updateSingleCell(int playerChanged, int row, int column) {
        Cell cell = gameBoard.getPlayer(playerChanged).getPlayerWindowPattern().getCell(row, column);
        Dice dice = cell.getDice() == null ? null : cell.getDice().copy();
        sendToAll(() -> new UpdateSingleCell(playerChanged, row, column, dice, cell.getValueRestriction(), cell.getColorRestriction()));
        updatePoints(playerChanged);
    }

    void updateToolCardCost(int toolCardChanged) {
        int cost = gameBoard.getToolCard()[toolCardChanged].getFavorToken();
        sendToAll(() -> new UpdateSingleToolCardCost(toolCardChanged, cost));
    }

    void updateSingleTurnRoundTrack(int roundChanged) {
        sendToAll(() -> new UpdateSingleTurnRoundTrack(roundChanged, copyOf(gameBoard.getRoundTrack()[roundChanged])));
    }

    private void updatePoints(int playerChanged) {
        sendPoints(playerChanged);
        sendToAll(() -> publicPoints(playerChanged));
    }

    private EventClient publicPoints(int player) {
        return new UpdatePublicPoint(player, gameBoard.calculatePoint(player).publicTotal(), gameBoard.publicSourcesOfPoints(player));
    }

    /**
     * Only the player receives the points: the private objective is still secret.
     */
    private void sendPoints(int player) {
        send(player, new UpdateCurrentPoint(gameBoard.calculatePoint(player).toArray(),
                Score.description(gameBoard.getObjectivePublicCard()), gameBoard.sourcesOfPoints(player)));
    }

    void updateStatPodium() {
        List<Score> ranking = gameBoard.calculateRanking();
        String[] description = Score.description(gameBoard.getObjectivePublicCard());
        ObjectivePrivateCard[] secrets = Arrays.stream(gameBoard.getPlayer()).map(Player::getPrivateObject).toArray(ObjectivePrivateCard[]::new);
        int[][] sources = Arrays.stream(gameBoard.getPlayer()).map(player -> player.getPrivateObject()
                .positions(player.getPlayerWindowPattern()).stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
        sendToAll(() -> new UpdateStatPodium(ranking.stream().map(Score::toArray).toArray(int[][]::new), description, secrets, sources));
    }

    private EventClient pool() {
        return new UpdateDicePool(copyOf(gameBoard.getDicePool()));
    }

    private EventClient turn() {
        return new UpdateInfoCurrentTurn(gameBoard.getCurrentRound(), gameBoard.getCurrentTurn());
    }

    private EventClient hand(int player) {
        return new UpdateSinglePlayerHand(player, copyOf(gameBoard.getPlayer(player).getHandDice()));
    }

    private EventClient token(int player) {
        return new UpdateSinglePlayerToken(player, gameBoard.getPlayer(player).getFavorToken());
    }

    private EventClient window(int player) {
        return new UpdateSingleWindow(player, gameBoard.getPlayer(player).getPlayerWindowPattern().copy());
    }
}
