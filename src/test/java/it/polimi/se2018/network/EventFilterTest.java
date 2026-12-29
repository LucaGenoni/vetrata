package it.polimi.se2018.network;

import it.polimi.se2018.model.dice.DiceStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.*;
import java.rmi.RemoteException;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What the program reads even where nobody has set a filter, as in the answers of RMI.
 */
class EventFilterTest {

    @BeforeAll
    static void protect() {
        EventFilter.protectProgram();
        EventFilter.protectProgram();
    }

    private static Object copy(Object object) throws IOException, ClassNotFoundException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ObjectOutputStream output = new ObjectOutputStream(bytes)) {
            output.writeObject(object);
        }
        try (ObjectInputStream input = new ObjectInputStream(new ByteArrayInputStream(bytes.toByteArray()))) {
            return input.readObject();
        }
    }

    @Test
    void theCollectionsThatCountHashesAreRefused() {
        Set<Object> nested = Set.of("a");
        for (int i = 0; i < 6; i++) nested = Set.of(nested);
        for (Object bomb : List.of(new HashSet<>(Set.of("a")), nested))
            assertThrows(InvalidClassException.class, () -> copy(bomb));
    }

    @Test
    void whatIsHiddenInAnErrorIsRefused() {
        Exception hiding = new Exception("Error") {
            private final Object hidden = new HashSet<>(Set.of("a"));
        };
        assertThrows(IOException.class, () -> copy(new RemoteException("Error", hiding)));
    }

    @Test
    void theErrorsAndTheDiceAreRead() throws Exception {
        assertEquals("Error", ((Exception) copy(new RemoteException("Error"))).getMessage());
        assertEquals(new DiceStack(), copy(new DiceStack()));
    }
}
