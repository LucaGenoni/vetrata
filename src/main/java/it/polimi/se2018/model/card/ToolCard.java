package it.polimi.se2018.model.card;

import it.polimi.se2018.exception.GameException;
import it.polimi.se2018.model.Player;
import it.polimi.se2018.model.effect.EffectGame;

import java.io.Serializable;
import java.util.List;
import java.util.function.Supplier;

/**
 * A tool card. The players receive only its description: how it works stays on the server.
 * Card id starts from 0 instead of 1.
 *
 * @author Matteo Formentin
 */
public class ToolCard implements Serializable {
    private static final int FIRST_COST = 1;
    private static final int NEXT_COST = 2;

    private final int id;
    private final String name;
    private final String description;
    private int favorToken = FIRST_COST;

    private final transient ToolRequirement requirement;
    private final transient boolean repeatable;
    private final transient Supplier<List<EffectGame>> effects;

    /**
     * @param repeatable true if the player can stop after the first die moved and keep it ("up to" cards).
     * @param effects    creates the effects of the card, new ones at every use.
     */
    ToolCard(int id, String name, String description, ToolRequirement requirement, boolean repeatable,
             Supplier<List<EffectGame>> effects) {
        this.id = id;
        this.name = name;
        this.description = description;
        this.requirement = requirement;
        this.repeatable = repeatable;
        this.effects = effects;
    }

    /**
     * @return a card for the players, that doesn't change when the cost of this one does.
     */
    public ToolCard copy() {
        ToolCard copy = new ToolCard(id, name, description, requirement, repeatable, effects);
        copy.favorToken = favorToken;
        return copy;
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

    public int getFavorToken() {
        return favorToken;
    }

    public void setFavorToken(int favorToken) {
        this.favorToken = favorToken;
    }

    public boolean isRepeatable() {
        return repeatable;
    }

    /**
     * @return true if the card can be used on a die just drafted.
     */
    public boolean usesDraftedDie() {
        return requirement.draft() == ToolRequirement.Draft.USES_DRAFTED_DIE;
    }

    /**
     * @throws GameException if the player can't use the card now.
     */
    public void checkUsabilityToolCard(int round, Player player) throws GameException {
        requirement.check(round, player);
    }

    public boolean needsDraftPool(Player player) {
        return requirement.needsDraftPool(player);
    }

    public boolean usesRoundTrack() {
        return requirement.usesRoundTrack();
    }

    /**
     * @return the steps of the card for this player. Who has already drafted a die doesn't draft another one.
     */
    public List<EffectGame> createEffects(Player player) {
        List<EffectGame> steps = effects.get();
        return usesDraftedDie() && !player.getHandDice().isEmpty() ? steps.subList(1, steps.size()) : steps;
    }

    /**
     * After the first use the card costs more.
     */
    public void incrementUsage() {
        favorToken = NEXT_COST;
    }
}
