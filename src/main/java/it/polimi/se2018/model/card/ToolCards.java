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
                new ToolCard(0, "Pinza Sgrossatrice", """
                        Dopo aver scelto un dado, aumenta o diminuisci il valore del dado scelto di 1
                        Non puoi cambiare un 6 in 1 o un 1 in 6""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new IncreaseOrDecrease(), placeDrafted())),
                new ToolCard(1, "Pennello per Eglomise", """
                        Muovi un qualsiasi dado nella tua vetrata ignorando le restrizioni di colore
                        Devi rispettare tutte le altre restrizioni di piazzamento""", movesDice(1), false,
                        () -> moveOneDie(false, true)),
                new ToolCard(2, "Alesatore per lamina di rame", """
                        Muovi un qualsiasi dado nella tua vetrata ignorando le restrizioni di valore
                        Devi rispettare tutte le altre restrizioni di piazzamento""", movesDice(1), false,
                        () -> moveOneDie(true, false)),
                new ToolCard(3, "Lathekin",
                        "Muovi esattamente due dadi, rispettando tutte le restrizioni di piazzamento", movesDice(2), false,
                        () -> moveTwoDice(() -> null)),
                new ToolCard(4, "Taglierina Circolare",
                        "Dopo aver scelto un dado, scambia quel dado con un dado sul Tracciato dei Round",
                        new ToolRequirement(0, true, Turn.ANY, Draft.USES_DRAFTED_DIE), false,
                        () -> List.of(new DrawDice(), new SwapWithRoundTrack(), placeDrafted())),
                new ToolCard(5, "Pennello per Pasta Salda", """
                        Dopo aver scelto un dado, tira nuovamente quel dado
                        Se non puoi piazzarlo, riponilo nella Riserva""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new ChangeDiceValue(true), placeDrafted())),
                new ToolCard(6, "Martelletto", """
                        Tira nuovamente tutti i dadi della Riserva
                        Questa carta può essere usata solo durante il tuo secondo turno, prima di scegliere il secondo dado""",
                        new ToolRequirement(0, false, Turn.SECOND, Draft.BEFORE_DRAFTING), false,
                        () -> List.of(new RollDicePool())),
                new ToolCard(7, "Tenaglia a Rotelle", """
                        Dopo il tuo primo turno scegli immediatamente un altro dado
                        Salta il tuo secondo turno in questo round""",
                        new ToolRequirement(0, false, Turn.FIRST, Draft.AFTER_DRAFTING), false,
                        () -> List.of(new DrawAgain(), new DrawDice(), placeDrafted())),
                new ToolCard(8, "Riga in Sughero", """
                        Dopo aver scelto un dado, piazzalo in una casella che non sia adiacente a un altro dado
                        Devi rispettare tutte le restrizioni di piazzamento""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new InsertDice(false, true, true))),
                new ToolCard(9, "Tampone Diamantato", """
                        Dopo aver scelto un dado, giralo sulla faccia opposta
                        6 diventa 1, 5 diventa 2, 4 diventa 3 ecc.""", DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new ChangeDiceValue(false), placeDrafted())),
                new ToolCard(10, "Diluente per Pasta Salda", """
                        Dopo aver scelto un dado, riponilo nel Sacchetto, poi pescane uno dal Sacchetto
                        Scegli il valore del nuovo dado e piazzalo, rispettando tutte le restrizioni di piazzamento""",
                        DRAFTED_DIE, false,
                        () -> List.of(new DrawDice(), new FactoryEffect(), new SelectValue(), placeDrafted())),
                new ToolCard(11, "Taglierina Manuale", """
                        Muovi fino a due dadi dello stesso colore di un solo dado sul Tracciato dei Round
                        Devi rispettare tutte le restrizioni di piazzamento""",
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
