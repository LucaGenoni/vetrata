package it.polimi.se2018.list_event.event_received_by_view.event_from_model.setup;

import it.polimi.se2018.list_event.event_received_by_view.event_from_model.EventClientFromModel;
import it.polimi.se2018.list_event.event_received_by_view.event_from_model.ViewModelVisitor;
import it.polimi.se2018.model.card.ToolPrice;

/**
 * Sent only in the solo mode, before the cards.
 */
public class UpdateSoloRules extends EventClientFromModel {
    private final ToolPrice[] prices;

    /**
     * @param prices what pays each tool card, in the order of the table.
     */
    public UpdateSoloRules(ToolPrice[] prices) {
        this.prices = prices;
    }

    public ToolPrice[] getPrices() {
        return prices;
    }

    @Override
    public void acceptModelEvent(ViewModelVisitor visitor) {
        visitor.visit(this);
    }
}
