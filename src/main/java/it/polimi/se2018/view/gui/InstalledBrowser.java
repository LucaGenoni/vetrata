package it.polimi.se2018.view.gui;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.stream.Stream;

/**
 * Edge or Chrome of this computer, with a profile of its own that is thrown away: the one of the player is not touched.
 */
class InstalledBrowser implements HiddenBrowser {
    private static final Logger LOGGER = Logger.getLogger(InstalledBrowser.class.getName());
    private static final int SECONDS_TO_CLOSE = 3;

    @Override
    public Page open(String url) throws IOException {
        Path program = programs().filter(Files::isExecutable).findFirst()
                .orElseThrow(() -> new IOException("Neither Edge nor Chrome"));
        Path profile = Files.createTempDirectory("vetrata-");
        Process process = new ProcessBuilder(program.toString(), "--headless=new", "--user-data-dir=" + profile,
                "--no-first-run", "--no-default-browser-check", "--disable-extensions", "--disable-sync", "--mute-audio", url)
                .redirectOutput(ProcessBuilder.Redirect.DISCARD).redirectError(ProcessBuilder.Redirect.DISCARD).start();
        return () -> close(process, profile);
    }

    private static Stream<Path> programs() {
        String edge = "Microsoft/Edge/Application/msedge.exe";
        String chrome = "Google/Chrome/Application/chrome.exe";
        Stream<Path> windows = Stream.of("ProgramFiles(x86)", "ProgramFiles", "LOCALAPPDATA").map(System::getenv)
                .filter(Objects::nonNull).flatMap(folder -> Stream.of(Path.of(folder, edge), Path.of(folder, chrome)));
        return Stream.concat(windows, Stream.of(
                "/Applications/Google Chrome.app/Contents/MacOS/Google Chrome",
                "/Applications/Microsoft Edge.app/Contents/MacOS/Microsoft Edge",
                "/usr/bin/google-chrome", "/usr/bin/chromium", "/usr/bin/microsoft-edge").map(Path::of));
    }

    private static void close(Process process, Path profile) {
        List<ProcessHandle> children = process.descendants().toList();
        process.destroyForcibly();
        children.forEach(ProcessHandle::destroyForcibly);
        try {
            process.waitFor(SECONDS_TO_CLOSE, TimeUnit.SECONDS);
            deleteAll(profile);
        } catch (IOException ex) {
            LOGGER.log(Level.FINE, "The system will clean the temporary folder", ex);
        } catch (InterruptedException _) {
            Thread.currentThread().interrupt();
        }
    }

    private static void deleteAll(Path folder) throws IOException {
        try (Stream<Path> files = Files.walk(folder)) {
            for (Path file : files.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(file);
        }
    }
}
