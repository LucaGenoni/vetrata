package it.polimi.se2018.list_event.event_received_by_view.event_from_model.update_game;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;

/**
 * The points of a player and the dice they come from
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public class UpdateCurrentPoint extends EventClientFromModel {
    private final String[] description;
    private final int[] info;
    private final int[][][] sources;

    public UpdateCurrentPoint(int[] info, String[] description, int[][][] sources) {
        this.sources = sources;
        this.description = description;
        this.info = info;
    }

    /**
     * @return for each public objective and then for the private one, the groups of cells that give the points.
     */
    public int[][][] getSources() {
        return sources;
    }

    public String[] getDescription() {
        return description;
    }

    public String getDescription(int index) {
        return description[index];
    }

    public int[] getInfo() {
        return info;
    }

    public int getInfo(int index) {
        return info[index];
    }

    @Override
    public void acceptModelEvent(ViewModelVisitor visitor) {
        visitor.visit(this);
    }
}
