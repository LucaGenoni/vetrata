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
                new DifferentLine(0, "Righe di colori diversi", "riga piena con cinque colori diversi", 6, DiceFeature.COLOR, true),
                new DifferentLine(1, "Colonne di colori diversi", "colonna piena con quattro colori diversi", 5, DiceFeature.COLOR, false),
                new DifferentLine(2, "Righe di valori diversi", "riga piena con cinque valori diversi", 5, DiceFeature.VALUE, true),
                new DifferentLine(3, "Colonne di valori diversi", "colonna piena con quattro valori diversi", 4, DiceFeature.VALUE, false),
                new NumberPair(4, 1, 2),
                new NumberPair(5, 3, 4),
                new NumberPair(6, 5, 6),
                new DifferentSet(7, "Tutti i valori", "serie di dadi con tutti i valori da 1 a 6, ovunque siano\nUn dado conta in una serie sola", 5, DiceFeature.VALUE),
                new ColoredDiagonal(),
                new DifferentSet(9, "Tutti i colori", "serie di dadi con tutti e cinque i colori, ovunque siano\nUn dado conta in una serie sola", 4, DiceFeature.COLOR));
    }
}
