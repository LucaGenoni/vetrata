package it.polimi.se2018.utils;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

class ThreadTimerTest {
    private final ThreadTimer timer = new ThreadTimer();
    private final BlockingQueue<String> expired = new LinkedBlockingQueue<>();

    @Test
    void onlyTheLastCountdownExpires() throws InterruptedException {
        timer.start(Duration.ofMillis(30), () -> expired.add("first"));
        timer.start(Duration.ofMillis(60), () -> expired.add("second"));
        assertEquals("second", expired.poll(5, TimeUnit.SECONDS));
        assertNull(expired.poll(60, TimeUnit.MILLISECONDS));
        assertEquals(Duration.ZERO, timer.getTimeLeft());
    }

    @Test
    void aStoppedCountdownDoesNotExpire() throws InterruptedException {
        timer.start(Duration.ofMillis(30), () -> expired.add("stopped"));
        timer.stop();
        assertNull(expired.poll(100, TimeUnit.MILLISECONDS));
    }

    @Test
    void theTimeLeftGoesDown() {
        timer.start(Duration.ofMinutes(1), () -> {
        });
        Duration left = timer.getTimeLeft();
        assertTrue(left.compareTo(Duration.ofSeconds(50)) > 0 && left.compareTo(Duration.ofMinutes(1)) <= 0);
        timer.stop();
    }
}
