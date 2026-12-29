package it.polimi.se2018.web;

import it.polimi.se2018.utils.Timer;

import java.time.Duration;

/**
 * Tells when the task of the timer has been done, because it changes the game.
 */
record NotifyingTimer(Timer timer, Runnable afterTask) implements Timer {

    @Override
    public void start(Duration length, Runnable task) {
        timer.start(length, () -> {
            task.run();
            afterTask.run();
        });
    }

    @Override
    public void stop() {
        timer.stop();
    }

    @Override
    public Duration getTimeLeft() {
        return timer.getTimeLeft();
    }
}
