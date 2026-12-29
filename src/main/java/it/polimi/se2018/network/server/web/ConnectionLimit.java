package it.polimi.se2018.network.server.web;

import java.net.InetAddress;
import java.util.HashMap;
import java.util.Map;

/**
 * Counts the open connections, so that nobody can take them all.
 */
final class ConnectionLimit {
    private final int max;
    private final int maxPerAddress;
    private final Map<InetAddress, Integer> open = new HashMap<>();
    private int total;

    ConnectionLimit(int max, int maxPerAddress) {
        this.max = max;
        this.maxPerAddress = maxPerAddress;
    }

    /**
     * @return false if there is no room for another connection.
     */
    synchronized boolean enter(InetAddress address) {
        if (total >= max || open.getOrDefault(address, 0) >= maxPerAddress) return false;
        total++;
        open.merge(address, 1, Integer::sum);
        return true;
    }

    synchronized void leave(InetAddress address) {
        total--;
        open.computeIfPresent(address, (_, count) -> count == 1 ? null : count - 1);
    }
}
