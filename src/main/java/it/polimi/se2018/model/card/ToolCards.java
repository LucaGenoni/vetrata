package it.polimi.se2018.model.card;

import it.polimi.se2018.model.card.ToolRequirement.Draft;
import it.polimi.se2018.model.card.ToolRequirement.Turn;
import it.polimi.se2018.model.dice.DiceColor;
import it.polimi.se2018.model.effect.*;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * The twelve tool cards of the game, each one is a list of effects.
 *
 * @author Matteo Formentin
 */
final class ToolCards {
    private static final ToolRequirement DRAFTED_DIE = new ToolRequirement(0, false, Turn.ANY, Draft.USES_DRAFTED_DIE);

    private ToolCards() {
    }

    /**
     * @return new cards, never used.
     */
    static List<ToolCard> all() {
        return List.of(
                new ToolCard(0, "Lima", """
                        Prendi un dado e cambia il suo valore di 1, in più o in meno
                        Un 6 non può diventare 1, né un 1 diventare 6""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new IncreaseOrDecrease(), placeDrafted())),
                new ToolCard(1, "Smalto", """
                        Sposta un dado della tua vetrata, ignorando il colore della casella
                        Valore della casella e dadi vicini contano ancora""", movesDice(1), false,
                        () -> moveOneDie(false, true)),
                new ToolCard(2, "Stampo", """
                        Sposta un dado della tua vetrata, ignorando il valore della casella
                        Colore della casella e dadi vicini contano ancora""", movesDice(1), false,
                        () -> moveOneDie(true, false)),
                new ToolCard(3, "Restauro",
                        "Sposta esattamente due dadi della tua vetrata, uno alla volta, rispettando tutte le regole", movesDice(2), false,
                        () -> moveTwoDice(() -> null)),
                new ToolCard(4, "Baratto", """
                        Prendi un dado e scambialo con uno del tracciato dei round
                        Poi piazza il dado ricevuto""",
                        new ToolRequirement(0, true, Turn.ANY, Draft.USES_DRAFTED_DIE), false,
                        () -> List.of(new DrawDice(), new SwapWithRoundTrack(), placeDrafted())),
                new ToolCard(5, "Fornace", """
                        Prendi un dado, rilancialo e piazzalo
                        Se non entra in nessuna casella, torna nella riserva""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new ChangeDiceValue(true), placeDrafted())),
                new ToolCard(6, "Scossone", """
                        Rilancia tutti i dadi della riserva
                        Puoi usarla solo nel tuo secondo turno del round, prima di piazzare un dado""",
                        new ToolRequirement(0, false, Turn.SECOND, Draft.BEFORE_DRAFTING), false,
                        () -> List.of(new RollDicePool())),
                new ToolCard(7, "Doppio turno", """
                        Dopo aver piazzato un dado, piazzane subito un altro
                        Puoi usarla solo nel tuo primo turno del round: il secondo lo salti""",
                        new ToolRequirement(0, false, Turn.FIRST, Draft.AFTER_DRAFTING), false,
                        () -> List.of(new DrawAgain(), new DrawDice(), placeDrafted())),
                new ToolCard(8, "Vetro solitario", """
                        Prendi un dado e piazzalo dove non tocca altri dadi, neanche in diagonale
                        Colore e valore della casella contano ancora""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new InsertDice(false, true, true))),
                new ToolCard(9, "Capriola",
                        "Prendi un dado e giralo sottosopra: 1 diventa 6, 2 diventa 5, 3 diventa 4, e viceversa", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new ChangeDiceValue(false), placeDrafted())),
                new ToolCard(10, "Cambio di vetro", """
                        Prendi un dado, rimettilo nel sacchetto e pescane un altro a caso
                        Scegli il valore del nuovo dado, poi piazzalo""",
                        DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new FactoryEffect(), new SelectValue(), placeDrafted())),
                new ToolCard(11, "Tinta unita",
                        "Scegli il colore di un dado del tracciato dei round, poi sposta uno o due tuoi dadi di quel colore, "
                                + "rispettando tutte le regole",
                        new ToolRequirement(1, true, Turn.ANY, Draft.EMPTY_HAND), true,
                        ToolCards::moveTwoDiceOfAColor));
    }

    private static ToolRequirement movesDice(int minDiceInWindow) {
        return new ToolRequirement(minDiceInWindow, false, Turn.ANY, Draft.EMPTY_HAND);
    }

    private static InsertDice placeDrafted() {
        return new InsertDice(true, true, true);
    }

    private static List<EffectGame> moveOneDie(boolean colorRestriction, boolean valueRestriction) {
        RemoveDiceFromWindow removal = new RemoveDiceFromWindow();
        return List.of(removal, new InsertDice(true, colorRestriction, valueRestriction, removal));
    }

    /**
     * Two different dice, each one in another cell.
     */
    private static List<EffectGame> moveTwoDice(Supplier<DiceColor> allowedColor) {
        RemoveDiceFromWindow firstRemoval = new RemoveDiceFromWindow(allowedColor, null);
        InsertDice first = new InsertDice(true, true, true, firstRemoval);
        RemoveDiceFromWindow secondRemoval = new RemoveDiceFromWindow(allowedColor, first);
        return List.of(firstRemoval, first, secondRemoval, new InsertDice(true, true, true, secondRemoval));
    }

    private static List<EffectGame> moveTwoDiceOfAColor() {
        ChooseColorOfRoundTrack choice = new ChooseColorOfRoundTrack();
        List<EffectGame> effects = new ArrayList<>(List.of(choice));
        effects.addAll(moveTwoDice(choice::getColor));
        return effects;
    }
}
