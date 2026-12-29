package it.polimi.se2018.utils;

import java.time.Duration;

/**
 * A countdown that can be started again and stopped.
 * The game depends only on this interface, so it can run without threads.
 */
public interface Timer {

    /**
     * Starts the countdown. If it was already running, it starts again from the beginning.
     *
     * @param task what to do when the time is over.
     */
    void start(Duration length, Runnable task);

    /**
     * Stops the countdown, the task will not run.
     */
    void stop();

    /**
     * @return the time left, zero if the countdown is not running.
     */
    Duration getTimeLeft();
}
