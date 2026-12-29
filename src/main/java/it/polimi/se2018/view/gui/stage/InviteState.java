package it.polimi.se2018.view.gui.stage;

/**
 * An invitation: ready, impossible, or still to come if it has neither the link nor the problem.
 *
 * @param link    address to open, or null.
 * @param problem why there is no link, or null.
 */
public record InviteState(String link, String problem) {
    public static final InviteState PREPARING = new InviteState(null, null);
}
