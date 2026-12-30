package it.polimi.se2018.fair;

import it.polimi.se2018.utils.Timer;

import java.time.Duration;

/**
 * The countdown of a game that can be played again: the time stands still while something happens, and goes on only
 * when somebody says so.
 */
class GameTime implements Timer {
    private final Runnable onChange;
    private long now;
    private long due;
    private Runnable waiting;

    /**
     * @param onChange called when the countdown starts or stops.
     */
    GameTime(Runnable onChange) {
        this.onChange = onChange;
    }

    long now() {
        return now;
    }

    /**
     * @param time milliseconds from the beginning, not less than before.
     */
    void goTo(long time) {
        now = time;
    }

    boolean isRunning() {
        return waiting != null;
    }

    long getDue() {
        return due;
    }

    boolean isOver(long time) {
        return waiting != null && due <= time;
    }

    void expire() {
        Runnable task = waiting;
        waiting = null;
        task.run();
    }

    @Override
    public void start(Duration length, Runnable task) {
        due = now + length.toMillis();
        waiting = task;
        onChange.run();
    }

    @Override
    public void stop() {
        waiting = null;
        onChange.run();
    }

    @Override
    public Duration getTimeLeft() {
        return waiting == null ? Duration.ZERO : Duration.ofMillis(Math.max(0, due - now));
    }
}
