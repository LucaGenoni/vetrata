package it.polimi.se2018.model;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.exception.gameboard_exception.CurrentPlayerException;
import it.polimi.se2018.exception.gameboard_exception.GameIsBlockedException;
import it.polimi.se2018.exception.gameboard_exception.WindowPatternAlreadyTakenException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyDrawANewDiceException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyUseToolCardException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.ColorNotRightException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.NoEnoughTokenException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.RoundTrackIndexException;
import it.polimi.se2018.model.card.Deck;
import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.ToolPrice;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.BalancedFactoryDice;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.dice.DiceStack;
import it.polimi.se2018.model.dice.FactoryDice;

import java.util.Arrays;
import java.util.List;
import java.util.Random;
import java.util.stream.IntStream;
import java.util.stream.Stream;

/**
 * Class that represents the game board for a game that contains all the information of the game.
 * Any variation must go through this class to be sure of the reliability of the game data.
 *
 * @author Luca Genoni
 */
public class GameBoard {
    public static final int ROUNDS = 10;
    private static final int WINDOWS_TO_CHOOSE = 4;

    private final Random random;
    private final List<WindowPatternCard> customWindows;
    private final Player[] player;
    private final GameRules rules;
    private final ToolCard[] toolCard;
    private final ObjectivePublicCard[] objectivePublicCard;
    private final DiceStack spentDice = new DiceStack();
    private final FactoryDice factoryDice;
    private final DiceStack[] roundTrack = new DiceStack[ROUNDS];
    private DiceStack dicePool = new DiceStack();
    private int currentRound;
    private int currentTurn = 1;
    private boolean stopGame = true;
    private UpdaterView updaterView;

    public GameBoard(String[] names) {
        this(names, new Random(), List.of());
    }

    /**
     * @param names         names of the players, in the order of the first round.
     * @param random        source of every random choice of the game.
     * @param customWindows windows to add to the ones of the game.
     */
    public GameBoard(String[] names, Random random, List<WindowPatternCard> customWindows) {
        this(names, random, customWindows, GameRules.forPlayers(names.length));
    }

    /**
     * @param rules of the mode that is played: the solo mode has only one player.
     */
    public GameBoard(String[] names, Random random, List<WindowPatternCard> customWindows, GameRules rules) {
        if (rules.solo() && names.length != 1) throw new IllegalArgumentException("Il solitario è per una persona sola.");
        this.rules = rules;
        toolCard = new ToolCard[rules.toolCards()];
        objectivePublicCard = new ObjectivePublicCard[rules.publicCards()];
        this.random = random;
        this.customWindows = customWindows;
        player = Arrays.stream(names).map(Player::new).toArray(Player[]::new);
        factoryDice = new BalancedFactoryDice(random, player.length);
    }

    /**
     * Deals the cards. The first round starts when every player has chosen a window.
     *
     * @param updaterView who tells the players what changes.
     */
    public void startGame(UpdaterView updaterView) {
        this.updaterView = updaterView;
        Deck deck = new Deck(random, customWindows, player.length);
        for (Player aPlayer : player) {
            aPlayer.setPrivateObject(deck.drawObjectivePrivateCard());
            WindowPatternCard[] windows = new WindowPatternCard[WINDOWS_TO_CHOOSE];
            Arrays.setAll(windows, i -> deck.drawWindowPatternCard());
            aPlayer.setThe4WindowPattern(windows);
        }
        Arrays.setAll(toolCard, i -> deck.drawToolCard());
        Arrays.setAll(objectivePublicCard, i -> deck.drawObjectivePublicCard());
    }

    // ---- state

    public GameRules getRules() {
        return rules;
    }

    /**
     * @return the dice that have paid a tool card in the solo mode: they are out of the game.
     */
    public DiceStack getSpentDice() {
        return spentDice;
    }

    /**
     * @return the score to beat in the solo mode: the sum of the values on the round track.
     */
    public int getTarget() {
        return Arrays.stream(roundTrack).filter(dice -> dice != null).flatMap(List::stream).mapToInt(Dice::getValue).sum();
    }

    /**
     * @return true if the solo game is over and the player has made more points than the score to beat.
     */
    public boolean isSoloWon() {
        return rules.solo() && isOver() && calculatePoint(0).total() > getTarget();
    }

    /**
     * @return the round from 0 to 9, 10 at the end of the game.
     */
    public int getCurrentRound() {
        return currentRound;
    }

    /**
     * @return the turn of the round, starting from 1. There are two for each player.
     */
    public int getCurrentTurn() {
        return currentTurn;
    }

    /**
     * The turns go forward from the player that starts the round to the last one and then backward.
     *
     * @return the index of the player that has to play.
     */
    public int getIndexCurrentPlayer() {
        int step = isFirstHalf() ? currentTurn - 1 : 2 * player.length - currentTurn;
        return (currentRound + step) % player.length;
    }

    private boolean isFirstHalf() {
        return currentTurn <= player.length;
    }

    public DiceStack[] getRoundTrack() {
        return roundTrack;
    }

    public Player[] getPlayer() {
        return player;
    }

    public Player getPlayer(int index) {
        return player[index];
    }

    public ToolCard[] getToolCard() {
        return toolCard;
    }

    public ObjectivePublicCard[] getObjectivePublicCard() {
        return objectivePublicCard;
    }

    public DiceStack getDicePool() {
        return dicePool;
    }

    /**
     * @return true if no move is possible: before the first round and after the end of the game.
     */
    public boolean isStopGame() {
        return stopGame;
    }

    public boolean isOver() {
        return currentRound == ROUNDS;
    }

    /**
     * Blocks the game before its natural end.
     */
    public void stopGame() {
        stopGame = true;
    }

    private Player checkState(int indexPlayer) throws GameIsBlockedException, CurrentPlayerException {
        if (stopGame) throw new GameIsBlockedException();
        if (indexPlayer != getIndexCurrentPlayer()) throw new CurrentPlayerException();
        return player[indexPlayer];
    }

    // ---- turns

    /**
     * Sets the window of a player, the last choice starts the first round.
     */
    public void setWindowOfPlayer(int indexPlayer, int indexOfTheWindow) throws GameException {
        if (player[indexPlayer].getPlayerWindowPattern() != null) throw new WindowPatternAlreadyTakenException();
        player[indexPlayer].choosePlayerWindowPattern(indexOfTheWindow);
        if (rules.solo()) player[indexPlayer].dropTokens();
        updaterView.updateWindow(indexPlayer);
        updaterView.updatePlayerToken(indexPlayer);
        if (isEveryWindowSet()) {
            stopGame = false;
            startRound();
        }
    }

    public boolean isEveryWindowSet() {
        return Arrays.stream(player).noneMatch(aPlayer -> aPlayer.getPlayerWindowPattern() == null);
    }

    private void startRound() {
        currentTurn = 1;
        dicePool = new DiceStack();
        for (int i = 0; i < rules.dicePerRound(); i++) dicePool.add(factoryDice.createDice());
        startTurn();
        updaterView.updateDicePool();
    }

    private void startTurn() {
        player[getIndexCurrentPlayer()].startTurn(isFirstHalf());
        updaterView.updateInfoCurrentTurn();
    }

    /**
     * Ends the turn of the current player. If it was the last one of the round it starts another round or ends the game.
     */
    public void nextPlayer(int indexPlayerEnded) throws GameException {
        Player ended = checkState(indexPlayerEnded);
        if (!ended.getHandDice().isEmpty()) {
            dicePool.addAll(ended.getHandDice());
            ended.getHandDice().clear();
            updaterView.updatePlayerHand(indexPlayerEnded);
            updaterView.updateDicePool();
        }
        do currentTurn++;
        while (!isFirstHalf() && currentTurn <= 2 * player.length && player[getIndexCurrentPlayer()].isSkipSecondTurn());
        if (currentTurn <= 2 * player.length) startTurn();
        else endRound();
    }

    private void endRound() {
        roundTrack[currentRound] = dicePool;
        updaterView.updateSingleTurnRoundTrack(currentRound);
        currentRound++;
        if (isOver()) {
            stopGame = true;
            updaterView.updateStatPodium();
        } else {
            startRound();
        }
    }

    // ---- points

    Score calculatePoint(int indexPlayer) {
        return pointsWith(indexPlayer, player[indexPlayer].getPlayerWindowPattern());
    }

    private Score pointsWith(int indexPlayer, WindowPatternCard window) {
        return Score.of(indexPlayer, player[indexPlayer], window, objectivePublicCard, rules.pointsPerEmptyCell());
    }

    /**
     * @return the dice that give points for each public objective, in groups of positions: each group reaches the
     * objective once.
     */
    int[][][] publicSourcesOfPoints(int indexPlayer) {
        WindowPatternCard window = player[indexPlayer].getPlayerWindowPattern();
        return Arrays.stream(objectivePublicCard).map(card -> toArrays(card.groups(window))).toArray(int[][][]::new);
    }

    /**
     * @return the same as {@link #publicSourcesOfPoints}, and at the end the dice of the private objective: only for
     * the player.
     */
    int[][][] sourcesOfPoints(int indexPlayer) {
        List<List<Integer>> secret = player[indexPlayer].getPrivateObject()
                .positions(player[indexPlayer].getPlayerWindowPattern()).stream().map(List::of).toList();
        return Stream.concat(Arrays.stream(publicSourcesOfPoints(indexPlayer)), Stream.<int[][]>of(toArrays(secret)))
                .toArray(int[][][]::new);
    }

    private static int[][] toArrays(List<List<Integer>> groups) {
        return groups.stream().map(group -> group.stream().mapToInt(Integer::intValue).toArray()).toArray(int[][]::new);
    }

    /**
     * @return the points of all the players, starting from the winner.
     */
    List<Score> calculateRanking() {
        int lastStartPlayer = (ROUNDS - 1) % player.length;
        return IntStream.range(0, player.length)
                .mapToObj(this::calculatePoint)
                .sorted(Score.ranking(lastStartPlayer, player.length))
                .toList();
    }

    /**
     * @param cells the cells to try.
     * @return how each number of {@link Score#toArray()} would change with the die in hand in each of them, null in the
     * others.
     */
    public int[][][] gainsOfDiceInHand(int indexPlayer, boolean[][] cells) {
        Player current = player[indexPlayer];
        int[] now = calculatePoint(indexPlayer).toArray();
        int[][][] gains = new int[cells.length][][];
        for (int row = 0; row < cells.length; row++) {
            gains[row] = new int[cells[row].length][];
            for (int column = 0; column < cells[row].length; column++) {
                if (!cells[row][column]) continue;
                WindowPatternCard next = current.getPlayerWindowPattern().copy();
                next.getCell(row, column).setDice(current.getHandDice().getFirst());
                int[] then = pointsWith(indexPlayer, next).toArray();
                gains[row][column] = IntStream.range(0, now.length).map(i -> then[i] - now[i]).toArray();
            }
        }
        return gains;
    }

    // ---- moves, used by the effects

    public void addNewDiceToHandFromDicePool(int indexPlayer, int indexDicePool) throws GameException {
        Player current = checkState(indexPlayer);
        if (current.isHasDrawNewDice()) throw new AlreadyDrawANewDiceException();
        current.drawDice(dicePool.getDice(indexDicePool));
        dicePool.remove(indexDicePool);
        updaterView.updatePlayerHand(indexPlayer);
        updaterView.updateDicePool();
    }

    /**
     * Places the die in hand, see {@link WindowPatternCard#insertDice(int, int, Dice, boolean, boolean, boolean)}.
     *
     * @param drafted true for the die drafted in this turn, false for one moved from another cell.
     */
    public void insertDice(int indexPlayer, int row, int column, boolean adjacentRestriction, boolean colorRestriction,
                           boolean valueRestriction, boolean drafted) throws GameException {
        checkState(indexPlayer).insertDice(row, column, adjacentRestriction, colorRestriction, valueRestriction, drafted);
        updateHandAndCell(indexPlayer, row, column);
    }

    /**
     * Puts the die just drafted back in its place.
     */
    public void putBackDraftedDice(int indexPlayer, int indexDicePool) throws GameException {
        dicePool.add(indexDicePool, checkState(indexPlayer).undoDraw());
        updaterView.updatePlayerHand(indexPlayer);
        updaterView.updateDicePool();
    }

    public ToolCard getToolCard(int indexOfToolInGame) throws GameException {
        if (indexOfToolInGame < 0 || indexOfToolInGame >= toolCard.length)
            throw new GameException("Questa carta strumento non esiste");
        return toolCard[indexOfToolInGame];
    }

    /**
     * @throws GameException if the player can't use the card now, with the reason.
     */
    public void checkToolCard(int indexPlayer, int indexOfToolInGame) throws GameException {
        Player current = checkState(indexPlayer);
        ToolCard card = getToolCard(indexOfToolInGame);
        // in the solo mode the cost of a card is the number of times it can still be used
        if (rules.solo() && card.getFavorToken() == 0) throw new GameException("Hai già usato questa carta");
        if (current.isHasUsedToolCard()) throw new AlreadyUseToolCardException();
        card.checkUsabilityToolCard(currentRound, current);
        if (rules.solo()) checkPayment(current, card);
        else if (card.getFavorToken() > current.getFavorToken()) throw new NoEnoughTokenException();
    }

    /**
     * The die that pays is gone before the effects of the card: what they need must still be there.
     */
    private void checkPayment(Player current, ToolCard card) throws GameException {
        // every die of a round can be taken or spent, so the track can stay empty
        if (card.usesRoundTrack() && getTarget() == 0) throw new GameException("Il tracciato dei round è vuoto");
        ToolPrice price = ToolPrice.of(card.getId());
        if (dicePool.stream().noneMatch(price::accepts))
            throw new GameException("Nella riserva manca " + price.die());
        if (card.needsDraftPool(current) && dicePool.size() < 2)
            throw new GameException("Pagandola non resterebbe un altro dado");
    }

    /**
     * @return the dice of the draft pool that can pay the card.
     */
    public DiceStack diceThatPay(int indexOfToolInGame) {
        ToolPrice price = ToolPrice.of(toolCard[indexOfToolInGame].getId());
        DiceStack dice = new DiceStack();
        dicePool.stream().filter(price::accepts).map(Dice::copy).forEach(dice::add);
        return dice;
    }

    /**
     * The die leaves the game: it does not go to the round track.
     */
    public void spendDie(int indexPlayer, int indexOfToolInGame, int indexDicePool) throws GameException {
        checkState(indexPlayer);
        Dice die = dicePool.getDice(indexDicePool);
        ToolPrice price = ToolPrice.of(getToolCard(indexOfToolInGame).getId());
        if (!price.accepts(die)) throw new GameException("Per questa carta serve " + price.die() + ".");
        dicePool.remove(indexDicePool);
        spentDice.add(die);
        updaterView.updateDicePool();
    }

    /**
     * The card has not been used after all: the last die spent is again where it was.
     */
    public void giveBackSpentDie(int indexPlayer, int indexDicePool) throws GameException {
        checkState(indexPlayer);
        dicePool.add(indexDicePool, spentDice.removeLast());
        updaterView.updateDicePool();
    }

    /**
     * Takes again in hand the die drafted and placed in this turn.
     */
    public void takeBackPlacedDice(int indexPlayer, int row, int column) throws GameException {
        checkState(indexPlayer).takeBackPlacedDice(row, column);
        updateHandAndCell(indexPlayer, row, column);
    }

    /**
     * Pays the tool card, its effects are up to the caller.
     *
     * @return the tokens paid.
     */
    public int useToolCard(int indexPlayer, int indexOfToolInGame) throws GameException {
        checkToolCard(indexPlayer, indexOfToolInGame);
        ToolCard card = getToolCard(indexOfToolInGame);
        int cost = rules.solo() ? 0 : card.getFavorToken();
        player[indexPlayer].useToolCard(cost);
        if (rules.solo()) card.setFavorToken(0);
        else card.incrementUsage();
        updateTokens(indexPlayer, indexOfToolInGame);
        return cost;
    }

    /**
     * The card has not been used after all: the player has the tokens again and it costs as before.
     */
    public void giveBackToolCard(int indexPlayer, int indexOfToolInGame, int cost) throws GameException {
        checkState(indexPlayer).giveBackToolCard(cost);
        getToolCard(indexOfToolInGame).setFavorToken(rules.solo() ? 1 : cost);
        updateTokens(indexPlayer, indexOfToolInGame);
    }

    private void updateTokens(int indexPlayer, int indexOfToolInGame) {
        updaterView.updatePlayerToken(indexPlayer);
        updaterView.updateToolCardCost(indexOfToolInGame);
    }

    /**
     * Takes in hand a die of the window.
     *
     * @param allowedColor the only color that can be moved, null for any.
     */
    public void moveDiceFromWindowPatternToHand(int indexPlayer, int row, int column, DiceColor allowedColor) throws GameException {
        Player current = checkState(indexPlayer);
        current.removeDiceFromWindowAndAddToHand(row, column);
        if (allowedColor != null && current.getHandDice().getFirst().getColor() != allowedColor) {
            current.putBackDiceInWindow(row, column);
            throw new ColorNotRightException();
        }
        updateHandAndCell(indexPlayer, row, column);
    }

    /**
     * Puts the die in hand in the cell where it was taken from.
     */
    public void putBackDiceInWindow(int indexPlayer, int row, int column) throws GameException {
        checkState(indexPlayer).putBackDiceInWindow(row, column);
        updateHandAndCell(indexPlayer, row, column);
    }

    private void updateHandAndCell(int indexPlayer, int row, int column) {
        updaterView.updatePlayerHand(indexPlayer);
        updaterView.updateSingleCell(indexPlayer, row, column);
    }

    public void changeDiceBetweenHandAndFactory(int indexPlayer) throws GameException {
        Player current = checkState(indexPlayer);
        factoryDice.removeDice(current.removeDiceFromHand());
        current.addDiceToHand(factoryDice.createDice());
        updaterView.updatePlayerHand(indexPlayer);
    }

    /**
     * @param round finished round.
     * @param index position of the die in the round.
     */
    public Dice getDiceOfRoundTrack(int round, int index) throws GameException {
        if (round < 0 || round >= currentRound) throw new RoundTrackIndexException();
        return roundTrack[round].getDice(index);
    }

    public void changeDiceBetweenHandAndRoundTrack(int indexPlayer, int round, int index) throws GameException {
        Player current = checkState(indexPlayer);
        Dice fromTrack = getDiceOfRoundTrack(round, index);
        roundTrack[round].set(index, current.removeDiceFromHand());
        current.addDiceToHand(fromTrack);
        updaterView.updatePlayerHand(indexPlayer);
        updaterView.updateSingleTurnRoundTrack(round);
    }

    public void rollDicePool(int indexPlayer) throws GameException {
        checkState(indexPlayer);
        dicePool.reRollAllDiceInStack(random);
        updaterView.updateDicePool();
    }

    public void rollDiceInHand(int indexPlayer) throws GameException {
        checkState(indexPlayer).rollDiceInHand(random);
        updaterView.updatePlayerHand(indexPlayer);
    }

    public void oppositeFaceDice(int indexPlayer) throws GameException {
        checkState(indexPlayer).oppositeFaceDice();
        updaterView.updatePlayerHand(indexPlayer);
    }

    public void setValueDiceHand(int indexPlayer, int value) throws GameException {
        checkState(indexPlayer).setValueDiceHand(value);
        updaterView.updatePlayerHand(indexPlayer);
    }

    public void increaseOrDecrease(int indexPlayer, boolean increase) throws GameException {
        checkState(indexPlayer).increaseOrDecrease(increase);
        updaterView.updatePlayerHand(indexPlayer);
    }

    public void drawAgainAndSkipSecondTurn(int indexPlayer) throws GameException {
        checkState(indexPlayer).drawAgainAndSkipSecondTurn();
    }

    public void undoDrawAgain(int indexPlayer) throws GameException {
        checkState(indexPlayer).undoDrawAgain();
    }
}
