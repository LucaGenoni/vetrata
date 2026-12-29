package it.polimi.se2018.list_event.event_received_by_view.event_from_model;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;
import it.polimi.se2018.list_event.event_received_by_view.ViewVisitor;

/**
 * Abstract void class for the event read by the view in a game, implements Serializable.
 * EventClientFromModel are produced by the model.
 *
 * @author Luca Genoni
 * @author Matteo Formentin
 */
public abstract class EventClientFromModel extends EventClient {
    @Override
    public void acceptGeneric(ViewVisitor viewVisitor) {
        viewVisitor.visit(this);
    }

    public abstract void acceptModelEvent(ViewModelVisitor visitor);
}
