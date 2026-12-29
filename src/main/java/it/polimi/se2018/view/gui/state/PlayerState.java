package it.polimi.se2018.view.gui.state;

import java.util.List;

/**
 * What everybody can see of a player.
 *
 * @param window null until the player has chosen one.
 * @param publicPoints points without the ones of the private objective, null until they are known.
 */
public record PlayerState(String name, int tokens, WindowState window, List<Die> hand, Integer publicPoints) {

    static final PlayerState UNKNOWN = new PlayerState("", 0, null, List.of(), null);

    PlayerState withName(String newName) {
        return new PlayerState(newName, tokens, window, hand, publicPoints);
    }

    PlayerState withTokens(int newTokens) {
        return new PlayerState(name, newTokens, window, hand, publicPoints);
    }

    PlayerState withWindow(WindowState newWindow) {
        return new PlayerState(name, tokens, newWindow, hand, publicPoints);
    }

    PlayerState withHand(List<Die> newHand) {
        return new PlayerState(name, tokens, window, newHand, publicPoints);
    }

    PlayerState withPublicPoints(int newPoints) {
        return new PlayerState(name, tokens, window, hand, newPoints);
    }
}
