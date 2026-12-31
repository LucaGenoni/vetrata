package it.polimi.se2018.view.gui.state;

import java.util.List;

/**
 * What everybody can see of a player.
 *
 * @param window null until the player has chosen one.
 * @param publicPoints points without the ones of the private objective, null until they are known.
 * @param sources where the points of each public objective come from.
 * @param secret the private objective, null until the end of the game.
 * @param secretCells where the points of the private objective come from, empty until the end of the game.
 */
public record PlayerState(String name, int tokens, WindowState window, List<Die> hand, Integer publicPoints, int[][][] sources,
                          CardState secret, int[] secretCells) {

    static final PlayerState UNKNOWN = new PlayerState("", 0, null, List.of(), null, new int[0][][], null, new int[0]);

    PlayerState withName(String newName) {
        return new PlayerState(newName, tokens, window, hand, publicPoints, sources, secret, secretCells);
    }

    PlayerState withTokens(int newTokens) {
        return new PlayerState(name, newTokens, window, hand, publicPoints, sources, secret, secretCells);
    }

    PlayerState withWindow(WindowState newWindow) {
        return new PlayerState(name, tokens, newWindow, hand, publicPoints, sources, secret, secretCells);
    }

    PlayerState withHand(List<Die> newHand) {
        return new PlayerState(name, tokens, window, newHand, publicPoints, sources, secret, secretCells);
    }

    PlayerState withPublicPoints(int newPoints, int[][][] newSources) {
        return new PlayerState(name, tokens, window, hand, newPoints, newSources, secret, secretCells);
    }

    PlayerState withSecret(CardState newSecret, int[] newSecretCells) {
        return new PlayerState(name, tokens, window, hand, publicPoints, sources, newSecret, newSecretCells);
    }
}
