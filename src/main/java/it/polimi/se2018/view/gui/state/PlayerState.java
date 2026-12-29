package it.polimi.se2018.view.gui.state;

import java.util.List;

/**
 * What everybody can see of a player.
 *
 * @param window null until the player has chosen one.
 */
public record PlayerState(String name, int tokens, WindowState window, List<Die> hand) {

    static final PlayerState UNKNOWN = new PlayerState("", 0, null, List.of());

    PlayerState withName(String newName) {
        return new PlayerState(newName, tokens, window, hand);
    }

    PlayerState withTokens(int newTokens) {
        return new PlayerState(name, newTokens, window, hand);
    }

    PlayerState withWindow(WindowState newWindow) {
        return new PlayerState(name, tokens, newWindow, hand);
    }

    PlayerState withHand(List<Die> newHand) {
        return new PlayerState(name, tokens, window, newHand);
    }
}
