package it.polimi.se2018.model.card.objective_private_card;

import it.polimi.se2018.model.card.window_pattern_card.WindowPatternCard;
import it.polimi.se2018.model.dice.Dice;
import it.polimi.se2018.model.dice.DiceColor;

import java.io.Serializable;
import java.util.List;

/**
 * The secret objective of a player: one point for every value on the dice of its color, or on the dice in its cells.
 * The ones of the cells are in the deck only with 5 or 6 players, when the colors are not enough.
 *
 * @author Matteo Formentin
 */
public class ObjectivePrivateCard implements Serializable {
    /**
     * Cells of the window, four as the dice that a color usually has in it: row * 5 + column.
     */
    public enum Cells {
        CORNERS("Gli angoli", "nei quattro angoli", 0, 4, 15, 19),
        SIDES("I fianchi", "in mezzo ai due lati", 5, 9, 10, 14),
        MIDDLE("La colonna di mezzo", "nella terza colonna", 2, 7, 12, 17),
        GEMS("Le quattro gemme", "nelle righe 2 e 3, colonne 2 e 4", 6, 8, 11, 13),
        RISING("La scala che sale", "in diagonale, dal basso a sinistra", 3, 7, 11, 15),
        FALLING("La scala che scende", "in diagonale, verso il basso a destra", 1, 7, 13, 19);

        private final String title;
        private final String where;
        private final List<Integer> positions;

        Cells(String title, String where, Integer... positions) {
            this.title = title;
            this.where = where;
            this.positions = List.of(positions);
        }

        public List<Integer> positions() {
            return positions;
        }
    }

    private final DiceColor diceColor;
    private final Cells cells;

    public ObjectivePrivateCard(DiceColor diceColor) {
        this.diceColor = diceColor;
        cells = null;
    }

    public ObjectivePrivateCard(Cells cells) {
        diceColor = null;
        this.cells = cells;
    }

    /**
     * @return from 0 to 4 for the colors, then the ones of the cells.
     */
    public int getId() {
        return cells == null ? diceColor.ordinal() : DiceColor.values().length + cells.ordinal();
    }

    /**
     * @return null if the objective is made of cells.
     */
    public DiceColor getDiceColor() {
        return diceColor;
    }

    public String getName() {
        return cells == null ? "Dadi " + adjective() : cells.title;
    }

    public String getDescription() {
        return "Sommi i valori dei tuoi dadi " + (cells == null ? adjective() : cells.where) + "\nUn 5, per esempio, vale 5 punti";
    }

    private String adjective() {
        return switch (diceColor) {
            case RED -> "rossi";
            case YELLOW -> "gialli";
            case GREEN -> "verdi";
            case BLUE -> "blu";
            case PURPLE -> "viola";
        };
    }

    public int calculatePoint(WindowPatternCard window) {
        return positions(window).stream().mapToInt(position -> window.getDice(position).getValue()).sum();
    }

    /**
     * @return where the dice that give its points are, see {@link WindowPatternCard#positionsWhere}.
     */
    public List<Integer> positions(WindowPatternCard window) {
        return window.positionsWhere((row, column) -> {
            Dice dice = window.getCell(row, column).getDice();
            return dice != null && (cells == null ? dice.getColor() == diceColor
                    : cells.positions.contains(row * window.getMatrix()[0].length + column));
        });
    }
}
