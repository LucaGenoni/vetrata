package it.polimi.se2018.exception.gameboard_exception.cell_exception;

/**
 * @author Luca Genoni
 */
public class NoDiceInThisCell extends CellException {
    public NoDiceInThisCell() {
        super("Non ci sono dadi da rimuovere in questa casella");
    }
}
