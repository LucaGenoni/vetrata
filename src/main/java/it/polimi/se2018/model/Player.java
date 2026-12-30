package it.polimi.se2018.model;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyDrawANewDiceException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.AlreadyPlaceANewDiceException;
import it.polimi.se2018.exception.gameboard_exception.player_state_exception.NoDiceInHandException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.FlowTurnException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.NoEnoughTokenException;
import it.polimi.se2018.exception.gameboard_exception.tool_exception.ValueDiceWrongException;
import it.polimi.se2018.exception.gameboard_exception.window_exception.WindowRestriction;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceStack;

import java.util.Random;

/**
 * A player of the game: cards, dice in hand and what has already been done in the turn.
 *
 * @author Matteo Formentin
 * @author Luca Genoni
 */
public class Player {
    private final String nickname;
    private final DiceStack handDice = new DiceStack();
    private ObjectivePrivateCard privateObject;
    private WindowPatternCard[] the4WindowPattern;
    private WindowPatternCard playerWindowPattern;
    private int favorToken;
    private boolean firstTurn = true;
    private boolean skipSecondTurn;
    private boolean hasDrawNewDice;
    private boolean hasPlaceANewDice;
    private boolean hasUsedToolCard;

    public Player(String nickname) {
        this.nickname = nickname;
    }

    public String getNickname() {
        return nickname;
    }

    public int getFavorToken() {
        return favorToken;
    }

    public ObjectivePrivateCard getPrivateObject() {
        return privateObject;
    }

    void setPrivateObject(ObjectivePrivateCard privateObject) {
        this.privateObject = privateObject;
    }

    WindowPatternCard[] getThe4WindowPattern() {
        return the4WindowPattern;
    }

    void setThe4WindowPattern(WindowPatternCard[] the4WindowPattern) {
        this.the4WindowPattern = the4WindowPattern;
    }

    /**
     * @return the window chosen by the player, null before the choice.
     */
    public WindowPatternCard getPlayerWindowPattern() {
        return playerWindowPattern;
    }

    public DiceStack getHandDice() {
        return handDice;
    }

    /**
     * @return true if it's the first of the two turns of the round.
     */
    public boolean isFirstTurn() {
        return firstTurn;
    }

    public boolean isHasDrawNewDice() {
        return hasDrawNewDice;
    }

    public boolean isHasPlaceANewDice() {
        return hasPlaceANewDice;
    }

    public boolean isHasUsedToolCard() {
        return hasUsedToolCard;
    }

    boolean isSkipSecondTurn() {
        return skipSecondTurn;
    }

    /**
     * The tokens are as many as the difficulty of the window.
     */
    void choosePlayerWindowPattern(int index) throws GameException {
        if (index < 0 || index >= the4WindowPattern.length) throw new GameException("Questa vetrata non esiste");
        playerWindowPattern = the4WindowPattern[index];
        favorToken = playerWindowPattern.getDifficulty();
    }

    /**
     * In the solo mode there are no tokens.
     */
    void dropTokens() {
        favorToken = 0;
    }

    void useToolCard(int cost) throws NoEnoughTokenException {
        if (cost > favorToken) throw new NoEnoughTokenException();
        hasUsedToolCard = true;
        favorToken -= cost;
    }

    /**
     * Prepares the player for a new turn.
     *
     * @param first true if it's the first turn of the round.
     */
    void startTurn(boolean first) {
        firstTurn = first;
        if (first) skipSecondTurn = false;
        hasUsedToolCard = false;
        hasDrawNewDice = false;
        hasPlaceANewDice = false;
    }

    /**
     * Lets the player draft a second die now, in exchange for the second turn of the round.
     */
    void drawAgainAndSkipSecondTurn() throws FlowTurnException {
        if (!firstTurn || skipSecondTurn) throw new FlowTurnException();
        skipSecondTurn = true;
        hasDrawNewDice = false;
        hasPlaceANewDice = false;
    }

    /**
     * The turn is again as after placing the first die.
     */
    void undoDrawAgain() {
        skipSecondTurn = false;
        hasDrawNewDice = true;
        hasPlaceANewDice = true;
    }

    void giveBackToolCard(int cost) {
        hasUsedToolCard = false;
        favorToken += cost;
    }

    // ---- dice in hand

    void drawDice(Dice dice) throws AlreadyDrawANewDiceException {
        if (hasDrawNewDice) throw new AlreadyDrawANewDiceException();
        handDice.addFirst(dice);
        hasDrawNewDice = true;
    }

    /**
     * The player hasn't drafted yet.
     */
    Dice undoDraw() throws NoDiceInHandException {
        hasDrawNewDice = false;
        return removeDiceFromHand();
    }

    void addDiceToHand(Dice dice) {
        handDice.addFirst(dice);
    }

    Dice removeDiceFromHand() throws NoDiceInHandException {
        Dice dice = getDiceInHand();
        handDice.removeFirst();
        return dice;
    }

    private Dice getDiceInHand() throws NoDiceInHandException {
        if (handDice.isEmpty()) throw new NoDiceInHandException();
        return handDice.getFirst();
    }

    void rollDiceInHand(Random random) throws NoDiceInHandException {
        getDiceInHand().rollDice(random);
    }

    void oppositeFaceDice() throws NoDiceInHandException {
        getDiceInHand().oppositeValue();
    }

    void increaseOrDecrease(boolean increase) throws ValueDiceWrongException, NoDiceInHandException {
        getDiceInHand().increaseOrDecrease(increase);
    }

    void setValueDiceHand(int value) throws ValueDiceWrongException, NoDiceInHandException {
        getDiceInHand().setValue(value);
    }

    // ---- window

    /**
     * Places the die in hand.
     *
     * @param drafted true for the die drafted in this turn, only one for each turn can be placed.
     */
    void insertDice(int line, int column, boolean adjacentRestriction, boolean colorRestriction,
                    boolean valueRestriction, boolean drafted) throws GameException {
        if (drafted && hasPlaceANewDice) throw new AlreadyPlaceANewDiceException();
        playerWindowPattern.insertDice(line, column, getDiceInHand(), adjacentRestriction, colorRestriction, valueRestriction);
        handDice.removeFirst();
        if (drafted) hasPlaceANewDice = true;
    }

    void takeBackPlacedDice(int line, int column) throws WindowRestriction {
        removeDiceFromWindowAndAddToHand(line, column);
        hasPlaceANewDice = false;
    }

    void removeDiceFromWindowAndAddToHand(int line, int column) throws WindowRestriction {
        handDice.addFirst(playerWindowPattern.removeDice(line, column));
    }

    void putBackDiceInWindow(int line, int column) throws GameException {
        playerWindowPattern.putBackDice(line, column, getDiceInHand());
        handDice.removeFirst();
    }
}
