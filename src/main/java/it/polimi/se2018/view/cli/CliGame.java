package it.polimi.se2018.view.cli;

import it.polimi.se2018.model.card.ToolCard;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;
import it.polimi.se2018.model.card.objective_public_card.ObjectivePublicCard;
import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.DiceStack;

import java.util.concurrent.TimeUnit;
import java.util.HashMap;
import java.util.Map;

/**
 * What this client knows of the game. Everything has a value from the start, so the updates can come in any order.
 * The threads that share it synchronize on the object itself.
 */
class CliGame {
    int id;
    private long deadline;
    int myIndex;
    int round;
    int turn = 1;
    String[] names = {};
    WindowPatternCard[] windowsToChoose = {};
    ToolCard[] toolCards = {};
    ObjectivePublicCard[] publicCards = {};
    ObjectivePrivateCard privateCard;
    DiceStack dicePool = new DiceStack();
    DiceStack[] roundTrack = {};
    /** Points at the end of the last round, null if they never came. */
    Integer points;

    final Map<Integer, WindowPatternCard> windows = new HashMap<>();
    final Map<Integer, DiceStack> hands = new HashMap<>();
    final Map<Integer, Integer> tokens = new HashMap<>();
    /** Points of each player without the private objective. */
    final Map<Integer, Integer> publicPoints = new HashMap<>();

    String name(int player) {
        return player >= 0 && player < names.length ? names[player] : "Giocatore " + (player + 1);
    }

    void setCountdown(int seconds) {
        deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(seconds);
    }

    int secondsLeft() {
        return (int) Math.ceilDiv(Math.max(0, deadline - System.nanoTime()), TimeUnit.SECONDS.toNanos(1));
    }

    WindowPatternCard myWindow() {
        return windows.get(myIndex);
    }

    DiceStack myHand() {
        return hands.getOrDefault(myIndex, new DiceStack());
    }

    /**
     * @return how many rounds have their dice on the track.
     */
    int filledRounds() {
        int filled = 0;
        while (filled < roundTrack.length && roundTrack[filled] != null) filled++;
        return filled;
    }
}
