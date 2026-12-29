package it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;

/**
 * The points that everybody can count on the table: all but the ones of the private objective.
 */
public class UpdatePublicPoint extends EventClientFromModel {
    private final int indexPlayer;
    private final int points;

    public UpdatePublicPoint(int indexPlayer, int points) {
        this.indexPlayer = indexPlayer;
        this.points = points;
    }

    public int getIndexPlayer() {
        return indexPlayer;
    }

    public int getPoints() {
        return points;
    }

    @Override
    public void acceptModelEvent(ViewModelVisitor visitor) {
        visitor.visit(this);
    }
}
