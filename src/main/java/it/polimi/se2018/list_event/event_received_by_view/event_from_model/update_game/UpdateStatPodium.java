package it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;

/**
 * The final ranking: a row of numbers for each player, from the winner to the last, and what each number is
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class UpdateStatPodium extends EventClientFromModel {
    private final int[][] sortedPlayer;
    private final String[] description;

    public UpdateStatPodium(int[][] sortedPlayer, String[] description) {
        this.sortedPlayer = sortedPlayer;
        this.description = description;
    }

    public String getDescription(int index) {
        return description[index];
    }

    public int[][] getSortedPlayer() {
        return sortedPlayer;
    }

    @Override
    public void acceptModelEvent(ViewModelVisitor visitor) {
        visitor.visit(this);
    }
}
