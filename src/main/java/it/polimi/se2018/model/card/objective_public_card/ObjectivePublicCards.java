package it.polimi.se2018.model.card.objective_public_card;

import java.util.List;

/**
 * The ten public objectives of the game.
 */
public final class ObjectivePublicCards {

    private ObjectivePublicCards() {
    }

    public static List<ObjectivePublicCard> all() {
        return List.of(
                new DifferentLine(0, "Righe di colori diversi", "Per ogni riga completa senza colori ripetuti", 6, DiceFeature.COLOR, true),
                new DifferentLine(1, "Colonne di colori diversi", "Per ogni colonna completa senza colori ripetuti", 5, DiceFeature.COLOR, false),
                new DifferentLine(2, "Righe di valori diversi", "Per ogni riga completa senza valori ripetuti", 5, DiceFeature.VALUE, true),
                new DifferentLine(3, "Colonne di valori diversi", "Per ogni colonna completa senza valori ripetuti", 4, DiceFeature.VALUE, false),
                new NumberPair(4, 1, 2),
                new NumberPair(5, 3, 4),
                new NumberPair(6, 5, 6),
                new DifferentSet(7, "Tutti i valori", "Per ogni gruppo di dadi con tutti i valori da 1 a 6, ovunque siano", 5, DiceFeature.VALUE),
                new ColoredDiagonal(),
                new DifferentSet(9, "Tutti i colori", "Per ogni gruppo di dadi con tutti e cinque i colori, ovunque siano", 4, DiceFeature.COLOR));
    }
}
