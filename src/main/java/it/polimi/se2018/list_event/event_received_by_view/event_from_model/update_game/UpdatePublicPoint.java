package it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;

/**
 * The points that everybody can count on the table: all but the ones of the private objective.
 */
public class UpdatePublicPoint extends EventClientFromModel {
    private final int indexPlayer;
    private final int points;
    private final int[][][] sources;

    public UpdatePublicPoint(int indexPlayer, int points, int[][][] sources) {
        this.sources = sources;
        this.indexPlayer = indexPlayer;
        this.points = points;
    }

    public int getIndexPlayer() {
        return indexPlayer;
    }

    public int getPoints() {
        return points;
    }

    /**
     * @return for each public objective, the groups of cells that give the points.
     */
    public int[][][] getSources() {
        return sources;
    }

    @Override
    public void acceptModelEvent(ViewModelVisitor visitor) {
        visitor.visit(this);
    }
}
