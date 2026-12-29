package it.polimi.se2018.model.card.objective_public_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;

import java.io.Serializable;
import java.util.List;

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
     * @param each  what gives the points, after "per ogni".
     * @param point points for each time that the objective is reached.
     */
    ObjectivePublicCard(int id, String name, String each, int point) {
        this.id = id;
        this.name = name;
        this.description = point + (point == 1 ? " punto" : " punti") + " per ogni " + each;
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
        return point * groups(window).size();
    }

    /**
     * The dice that reach the objective, one group for each time. No die is in two groups.
     *
     * @return the positions of the dice, see {@link WindowPatternCard#positionsWhere}.
     */
    public abstract List<List<Integer>> groups(WindowPatternCard window);
}
