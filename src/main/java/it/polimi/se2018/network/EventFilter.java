package it.polimi.se2018.network;

import java.io.ObjectInputFilter;
import java.lang.reflect.Proxy;

/**
 * The classes that each side accepts from the network, everything else is refused before being created.
 */
public final class EventFilter {

    /**
     * What the server accepts from a client: only the events for the server.
     */
    public static final ObjectInputFilter FROM_CLIENT = ObjectInputFilter.Config.createFilter(
            "maxdepth=5;maxarray=100;it.polimi.se2018.list_event.event_received_by_server.**;!*");

    /**
     * What a client accepts from the server: the events and the parts of the model they carry.
     */
    public static final ObjectInputFilter FROM_SERVER = ObjectInputFilter.Config.createFilter(
            "it.polimi.se2018.**;java.util.*;java.lang.Enum;java.lang.Number;java.lang.Integer;"
                    + "java.lang.Boolean;java.lang.String;!*");

    /**
     * What the server accepts when a RMI client connects: only the remote reference to call it back.
     */
    public static final ObjectInputFilter CLIENT_REFERENCE = EventFilter::checkReference;

    private static final ObjectInputFilter REFERENCE_CLASSES = ObjectInputFilter.Config.createFilter(
            "maxdepth=5;it.polimi.se2018.network.client.rmi.RMIClientInterface;java.rmi.Remote;"
                    + "java.lang.reflect.Proxy;java.rmi.server.RemoteObject;"
                    + "java.rmi.server.RemoteObjectInvocationHandler;!*");

    private EventFilter() {
    }

    private static ObjectInputFilter.Status checkReference(ObjectInputFilter.FilterInfo info) {
        // the class of a proxy has a generated name, its interfaces are checked one by one
        Class<?> type = info.serialClass();
        boolean proxy = type != null && Proxy.isProxyClass(type);
        return proxy ? ObjectInputFilter.Status.ALLOWED : REFERENCE_CLASSES.checkInput(info);
    }
}
