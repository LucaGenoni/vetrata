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
                new DifferentLine(0, "Colori diversi - Riga", "Righe senza colori ripetuti", 6, DiceFeature.COLOR, true),
                new DifferentLine(1, "Colori diversi - Colonna", "Colonne senza colori ripetuti", 5, DiceFeature.COLOR, false),
                new DifferentLine(2, "Sfumature diverse - Riga", "Righe senza sfumature ripetute", 5, DiceFeature.VALUE, true),
                new DifferentLine(3, "Sfumature diverse - Colonna", "Colonne senza sfumature ripetute", 4, DiceFeature.VALUE, false),
                new NumberPair(4, "Sfumature Chiare", 1, 2),
                new NumberPair(5, "Sfumature Medie", 3, 4),
                new NumberPair(6, "Sfumature Scure", 5, 6),
                new DifferentSet(7, "Sfumature Diverse", "Set di dadi di ogni valore ovunque", 5, DiceFeature.VALUE),
                new ColoredDiagonal(),
                new DifferentSet(9, "Varietà di Colore", "Set di dadi di ogni colore ovunque", 4, DiceFeature.COLOR));
    }
}
