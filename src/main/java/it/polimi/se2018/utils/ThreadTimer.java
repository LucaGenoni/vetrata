package it.polimi.se2018.utils;

import java.time.Duration;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * Timer that runs its task on a thread shared by all the timers of the program.
 */
public class ThreadTimer implements Timer {
    private static final ScheduledExecutorService SCHEDULER = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "Timer");
        thread.setDaemon(true);
        return thread;
    });

    private ScheduledFuture<?> scheduled;
    private int run;

    @Override
    public synchronized void start(Duration length, Runnable task) {
        stop();
        int thisRun = run;
        scheduled = SCHEDULER.schedule(() -> fire(thisRun, task), length.toMillis(), TimeUnit.MILLISECONDS);
    }

    @Override
    public synchronized void stop() {
        run++;
        if (scheduled != null) scheduled.cancel(false);
        scheduled = null;
    }

    @Override
    public synchronized Duration getTimeLeft() {
        if (scheduled == null) return Duration.ZERO;
        return Duration.ofMillis(Math.max(0, scheduled.getDelay(TimeUnit.MILLISECONDS)));
    }

    private void fire(int startedRun, Runnable task) {
        synchronized (this) {
            // stopped or started again while the scheduler was about to run it
            if (startedRun != run) return;
            scheduled = null;
        }
        // the task can block on the network, it must not hold the other timers
        Thread.ofVirtual().name("Timer task").start(task);
    }
}
