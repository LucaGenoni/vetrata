package it.polimi.se2018.view.gui;

/**
 * Plays a turn on the scene, trying to place a die, and then passes.
 */
final class AutoPlayer {

    private static final String CELLS = ".cell.selectable";

    private AutoPlayer() {
    }

    /**
     * Does nothing if it is not the turn of the player.
     */
    static void playTurn(GuiDriver player) {
        if (!player.hasButton("Passa il turno")) return;
        if (player.hasButton("Piazza un dado")) {
            player.press("Piazza un dado");
            player.click(".die.selectable", 0);
            place(player);
        }
        if (player.hasButton("Passa il turno")) player.press("Passa il turno");
    }

    /**
     * Tries the cells one after the other, until one is accepted or all have been refused.
     */
    static void place(GuiDriver player) {
        GuiDriver.await(() -> player.count(CELLS) > 0);
        int cells = player.count(CELLS);
        for (int i = 0; i < cells; i++) {
            player.click(CELLS, i);
            GuiDriver.await(() -> player.count(CELLS) > 0 || player.hasButton("Piazza un dado"));
            if (player.count(CELLS) == 0) return;
        }
    }
}
