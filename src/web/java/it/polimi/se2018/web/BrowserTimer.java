package it.polimi.se2018.web;

import it.polimi.se2018.utils.Timer;

import java.time.Duration;

/**
 * Timer on the clock of the page.
 */
class BrowserTimer implements Timer {
    private final Clock clock;
    private int scheduled;
    private double end;

    BrowserTimer(Clock clock) {
        this.clock = clock;
    }

    @Override
    public void start(Duration length, Runnable task) {
        stop();
        end = clock.now() + length.toMillis();
        scheduled = clock.schedule(() -> {
            end = 0;
            task.run();
        }, (int) length.toMillis());
    }

    @Override
    public void stop() {
        if (end != 0) clock.cancel(scheduled);
        end = 0;
    }

    @Override
    public Duration getTimeLeft() {
        return end == 0 ? Duration.ZERO : Duration.ofMillis(Math.max(0, Math.round(end - clock.now())));
    }
}
