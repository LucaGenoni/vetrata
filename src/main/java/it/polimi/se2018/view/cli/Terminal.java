package it.polimi.se2018.view.cli;

import java.lang.foreign.Arena;
import java.lang.foreign.FunctionDescriptor;
import java.lang.foreign.Linker;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.SymbolLookup;
import java.lang.foreign.ValueLayout;
import java.lang.invoke.MethodHandle;

/**
 * Says if the terminal shows colors. The old console of Windows does it only if the program asks.
 */
final class Terminal {
    private static final boolean COLORS = isTerminal() && System.getenv("NO_COLOR") == null && (!isWindows() || askWindows());

    private static final int BRIGHT = 90;

    /**
     * In the order of the codes of the terminal.
     */
    enum Color {
        BLACK, RED, GREEN, YELLOW, BLUE, MAGENTA, CYAN, WHITE
    }

    private Terminal() {
    }

    /**
     * @return false if the output goes to a file or to another program.
     */
    static boolean isTerminal() {
        return System.console() != null && System.console().isTerminal();
    }

    static boolean hasColors() {
        return COLORS;
    }

    /**
     * @return the text as it is if the terminal has no colors.
     */
    static String paint(Color color, String text) {
        return COLORS ? "\u001b[" + (BRIGHT + color.ordinal()) + "m" + text + "\u001b[0m" : text;
    }

    private static boolean isWindows() {
        return System.getProperty("os.name").startsWith("Windows");
    }

    /**
     * SetConsoleMode with ENABLE_VIRTUAL_TERMINAL_PROCESSING.
     */
    @SuppressWarnings("restricted") // the manifest of the JAR allows it
    private static boolean askWindows() {
        final int standardOutput = -11;
        final int virtualTerminal = 0x0004;
        try (Arena arena = Arena.ofConfined()) {
            SymbolLookup system = SymbolLookup.libraryLookup("kernel32", arena);
            Linker linker = Linker.nativeLinker();
            MethodHandle getHandle = linker.downcallHandle(system.findOrThrow("GetStdHandle"),
                    FunctionDescriptor.of(ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
            MethodHandle getMode = linker.downcallHandle(system.findOrThrow("GetConsoleMode"),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.ADDRESS));
            MethodHandle setMode = linker.downcallHandle(system.findOrThrow("SetConsoleMode"),
                    FunctionDescriptor.of(ValueLayout.JAVA_INT, ValueLayout.ADDRESS, ValueLayout.JAVA_INT));
            MemorySegment output = (MemorySegment) getHandle.invokeExact(standardOutput);
            MemorySegment mode = arena.allocate(ValueLayout.JAVA_INT);
            if ((int) getMode.invokeExact(output, mode) == 0) return false;
            return (int) setMode.invokeExact(output, mode.get(ValueLayout.JAVA_INT, 0) | virtualTerminal) != 0;
        } catch (Throwable _) {
            return false; // the game goes on without colors
        }
    }
}
