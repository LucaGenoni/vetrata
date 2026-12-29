package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;

import java.io.Serializable;

/**
 * An objective shared by all the players. The subclasses decide how a window scores.
 *
 * @author Matteo Formentin
 */
public abstract class ObjectivePublicCard implements Serializable {
    private final int id;
    private final String name;
    private final String description;
    private final int point;

    /**
     * @param point points for each time that the objective is reached.
     */
    ObjectivePublicCard(int id, String name, String description, int point) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.point = point;
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public int getPoint() {
        return point;
    }

    public int calculatePoint(WindowPatternCard window) {
        return point * count(window);
    }

    /**
     * @return how many times the window reaches the objective.
     */
    abstract int count(WindowPatternCard window);
}
