package it.polimi.se2018.network;

import it.polimi.se2018.list_event.event_received_by_view.EventClient;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * The events received by a client, read by the test in the order of arrival.
 */
public class EventLog {
    private static final long TIMEOUT_SECONDS = 10;

    private final BlockingQueue<EventClient> events = new LinkedBlockingQueue<>();

    public void add(EventClient event) {
        events.add(event);
    }

    public <E extends EventClient> E await(Class<E> type) {
        return await(type, _ -> true);
    }

    /**
     * Skips the events until the one wanted.
     */
    public <E extends EventClient> E await(Class<E> type, Predicate<E> condition) {
        while (true) {
            EventClient event = next(type);
            if (type.isInstance(event) && condition.test(type.cast(event))) return type.cast(event);
        }
    }

    /**
     * @return the classes of the events that arrive before the one wanted.
     */
    public List<Class<?>> typesBefore(Class<? extends EventClient> type) {
        List<Class<?>> types = new ArrayList<>();
        for (EventClient event = next(type); !type.isInstance(event); event = next(type)) types.add(event.getClass());
        return types;
    }

    private EventClient next(Class<?> wanted) {
        try {
            EventClient event = events.poll(TIMEOUT_SECONDS, TimeUnit.SECONDS);
            assertNotNull(event, () -> wanted.getSimpleName() + " never arrived");
            return event;
        } catch (InterruptedException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
