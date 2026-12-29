package it.polimi.se2018.web;

import org.teavm.jso.JSFunctor;
import org.teavm.jso.JSObject;

/**
 * The time, given by the page.
 */
public interface Clock extends JSObject {

    /**
     * @return milliseconds from any moment before.
     */
    double now();

    /**
     * @return the number to give to {@link #cancel(int)}.
     */
    int schedule(Task task, int milliseconds);

    void cancel(int scheduled);

    @JSFunctor
    interface Task extends JSObject {
        void run();
    }
}
