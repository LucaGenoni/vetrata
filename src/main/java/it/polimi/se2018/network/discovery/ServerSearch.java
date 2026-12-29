package it.polimi.se2018.network.discovery;

import java.util.List;

/**
 * Looks for the servers of the local network.
 */
public interface ServerSearch {

    /**
     * Waits for the answers, about a second.
     *
     * @return the servers in a fixed order, empty if there are none or the network does not let them answer.
     */
    List<FoundServer> find();
}
