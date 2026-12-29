package it.polimi.se2018.controller;

import it.polimi.se2018.utils.Timer;

import java.time.Duration;

/**
 * Timer that expires only when the test says so.
 */
public class ManualTimer implements Timer {
    private Duration length = Duration.ZERO;
    private Runnable task;

    @Override
    public void start(Duration length, Runnable task) {
        this.length = length;
        this.task = task;
    }

    @Override
    public void stop() {
        length = Duration.ZERO;
        task = null;
    }

    @Override
    public Duration getTimeLeft() {
        return length;
    }

    boolean isRunning() {
        return task != null;
    }

    public void expire() {
        Runnable expired = task;
        stop();
        expired.run();
    }
}
