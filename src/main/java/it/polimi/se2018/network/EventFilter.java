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
            "it.polimi.se2018.**;java.util.LinkedList;java.lang.Enum;java.lang.Number;java.lang.Integer;"
                    + "java.lang.Boolean;java.lang.String;!*");

    /**
     * What the server accepts when a RMI client connects: only the remote reference to call it back.
     */
    public static final ObjectInputFilter CLIENT_REFERENCE = EventFilter::checkReference;

    private static final ObjectInputFilter REFERENCE_CLASSES = ObjectInputFilter.Config.createFilter(
            "maxdepth=5;it.polimi.se2018.network.client.rmi.RMIClientInterface;java.rmi.Remote;"
                    + "java.lang.reflect.Proxy;java.rmi.server.RemoteObject;"
                    + "java.rmi.server.RemoteObjectInvocationHandler;!*");

    /**
     * The form of List.of in every exception, but also of Set.of, that must not be nested.
     */
    private static final String FIXED_COLLECTION = "java.util.CollSer";
    private static final int FIXED_COLLECTION_DEPTH = 4;

    private static final ObjectInputFilter PROGRAM_CLASSES = ObjectInputFilter.Config.createFilter(
            "maxdepth=20;it.polimi.se2018.**;java.lang.*;java.lang.reflect.*;java.rmi.**;sun.rmi.**;"
                    + "java.io.IOException;java.io.ObjectStreamException;java.io.InvalidClassException;"
                    + "java.util.ArrayList;java.util.LinkedList;java.util.Collections$EmptyList;java.util.Collections$UnmodifiableCollection;"
                    + "java.util.Collections$UnmodifiableList;java.util.Collections$UnmodifiableRandomAccessList;"
                    + "jdk.proxy1.*;jdk.proxy2.*;jdk.proxy3.*;!*");

    private EventFilter() {
    }

    /**
     * What the whole program accepts. RMI has no filter of its own for the answers of the other side, where anything
     * can hide in an exception. The collections that count hashes stay out: nested in each other they never end.
     */
    private static ObjectInputFilter.Status checkEverywhere(ObjectInputFilter.FilterInfo info) {
        Class<?> type = info.serialClass();
        if (type != null && type.getName().equals(FIXED_COLLECTION))
            return info.depth() <= FIXED_COLLECTION_DEPTH ? ObjectInputFilter.Status.ALLOWED : ObjectInputFilter.Status.REJECTED;
        return PROGRAM_CLASSES.checkInput(info);
    }

    /**
     * To be called before opening or using any connection. It can be called again.
     */
    public static synchronized void protectProgram() {
        if (ObjectInputFilter.Config.getSerialFilter() == null) ObjectInputFilter.Config.setSerialFilter(EventFilter::checkEverywhere);
    }

    private static ObjectInputFilter.Status checkReference(ObjectInputFilter.FilterInfo info) {
        // the class of a proxy has a generated name, its interfaces are checked one by one
        Class<?> type = info.serialClass();
        boolean proxy = type != null && Proxy.isProxyClass(type);
        return proxy ? ObjectInputFilter.Status.ALLOWED : REFERENCE_CLASSES.checkInput(info);
    }
}
