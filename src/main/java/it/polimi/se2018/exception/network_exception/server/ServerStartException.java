package it.polimi.se2018.exception.network_exception.server;

/**
 * @author Luca Genoni
 */
public class ServerStartException extends Exception {
    public ServerStartException(Throwable cause) {
        super("la porta è occupata o l'indirizzo non è di questo computer", cause);
    }
}
