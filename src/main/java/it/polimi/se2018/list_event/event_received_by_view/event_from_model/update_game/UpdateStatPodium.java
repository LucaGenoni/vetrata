package it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;
import it.polimi.se2018.model.card.objective_private_card.ObjectivePrivateCard;

/**
 * The final ranking: a row of numbers for each player, from the winner to the last, and what each number is.
 * The game is over, so it also tells the private objective of everybody: no other event does.
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class UpdateStatPodium extends EventClientFromModel {
    private final int[][] sortedPlayer;
    private final String[] description;
    private final ObjectivePrivateCard[] privateObjects;
    private final int[][] privateSources;

    /**
     * @param privateObjects the private objective of each player, by his index.
     * @param privateSources for each player, the positions of the dice that give the points of his private objective.
     */
    public UpdateStatPodium(int[][] sortedPlayer, String[] description, ObjectivePrivateCard[] privateObjects, int[][] privateSources) {
        this.sortedPlayer = sortedPlayer;
        this.description = description;
        this.privateObjects = privateObjects;
        this.privateSources = privateSources;
    }

    public String getDescription(int index) {
        return description[index];
    }

    public int[][] getSortedPlayer() {
        return sortedPlayer;
    }

    public ObjectivePrivateCard[] getPrivateObjects() {
        return privateObjects;
    }

    public int[][] getPrivateSources() {
        return privateSources;
    }

    @Override
    public void acceptModelEvent(ViewModelVisitor visitor) {
        visitor.visit(this);
    }
}
