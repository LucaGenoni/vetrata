package it.polimi.se2018.view.gui;

/**
 * Plays a turn on the scene, placing a die if one can be placed, and then passes.
 */
final class AutoPlayer {

    private static final String CELLS = ".cell.selectable";
    private static final String DICE = ".die.selectable";

    private AutoPlayer() {
    }

    /**
     * Does nothing if it is not the turn of the player.
     */
    static void playTurn(GuiDriver player) {
        if (!player.hasButton("Passa il turno")) return;
        if (player.count(DICE) > 0) {
            player.click(DICE, 0);
            place(player);
        }
        player.press("Passa il turno");
    }

    /**
     * Only the cells that accept the die can be chosen, so the first one is always right.
     */
    static void place(GuiDriver player) {
        player.click(CELLS, 0);
        player.awaitText("Mossa conclusa");
    }
}
