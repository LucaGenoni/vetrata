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
                        Prendi un dado e aumenta o diminuisci il suo valore di 1
                        Il 6 non diventa 1 e l'1 non diventa 6""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new IncreaseOrDecrease(), placeDrafted())),
                new ToolCard(1, "Smalto", """
                        Sposta un dado della tua vetrata, anche in una casella di un altro colore
                        Tutte le altre regole valgono""", movesDice(1), false,
                        () -> moveOneDie(false, true)),
                new ToolCard(2, "Stampo", """
                        Sposta un dado della tua vetrata, anche in una casella di un altro valore
                        Tutte le altre regole valgono""", movesDice(1), false,
                        () -> moveOneDie(true, false)),
                new ToolCard(3, "Restauro", """
                        Sposta due dadi diversi della tua vetrata, uno dopo l'altro
                        Tutte le regole valgono""", movesDice(2), false,
                        () -> moveTwoDice(() -> null)),
                new ToolCard(4, "Baratto",
                        "Prendi un dado e scambialo con uno del tracciato dei round, poi piazza quello ricevuto",
                        new ToolRequirement(0, true, Turn.ANY, Draft.USES_DRAFTED_DIE), false,
                        () -> List.of(new DrawDice(), new SwapWithRoundTrack(), placeDrafted())),
                new ToolCard(5, "Fornace", """
                        Prendi un dado e rilancialo, poi piazzalo
                        Se non entra in nessuna casella torna nella riserva""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new ChangeDiceValue(true), placeDrafted())),
                new ToolCard(6, "Scossone", """
                        Rilancia tutti i dadi della riserva
                        Si usa nel secondo turno del round, prima di piazzare un dado""",
                        new ToolRequirement(0, false, Turn.SECOND, Draft.BEFORE_DRAFTING), false,
                        () -> List.of(new RollDicePool())),
                new ToolCard(7, "Doppio turno", """
                        Dopo aver piazzato un dado, prendine subito un altro
                        Si usa nel primo turno del round, e il secondo lo salti""",
                        new ToolRequirement(0, false, Turn.FIRST, Draft.AFTER_DRAFTING), false,
                        () -> List.of(new DrawAgain(), new DrawDice(), placeDrafted())),
                new ToolCard(8, "Vetro solitario", """
                        Prendi un dado e piazzalo dove non tocca nessun altro dado, nemmeno in diagonale
                        Tutte le altre regole valgono""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new InsertDice(false, true, true))),
                new ToolCard(9, "Capriola",
                        "Prendi un dado e giralo sulla faccia opposta: 1 e 6, 2 e 5, 3 e 4 si scambiano", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new ChangeDiceValue(false), placeDrafted())),
                new ToolCard(10, "Cambio di vetro", """
                        Prendi un dado, rimettilo nel sacchetto e pescane un altro
                        Scegli tu il valore del dado nuovo, poi piazzalo""",
                        DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new FactoryEffect(), new SelectValue(), placeDrafted())),
                new ToolCard(11, "Tinta unita", """
                        Scegli il colore di un dado del tracciato dei round, poi sposta uno o due dadi di quel colore
                        Tutte le regole valgono""",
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
