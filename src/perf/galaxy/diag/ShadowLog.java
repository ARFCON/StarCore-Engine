package perf.galaxy.diag;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicLong;

/** File-backed shadow mismatch log; caps output and never throws into the game. */
public final class ShadowLog {
    private static final String FILE_NAME = "galaxy-index-shadow.log";
    private static final long STDERR_LIMIT = 10L;
    private static final long FILE_LIMIT = 200L;
    private static final AtomicLong STDERR_COUNT = new AtomicLong();
    private static final AtomicLong FILE_COUNT = new AtomicLong();

    private ShadowLog() {
    }

    public static void mismatch(String source, String message) {
        if (STDERR_COUNT.incrementAndGet() <= STDERR_LIMIT) {
            System.err.println("[galaxy-shadow] " + source + ": " + message);
        }
        if (FILE_COUNT.incrementAndGet() > FILE_LIMIT) {
            return;
        }
        try {
            String dir = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
            Path path = Paths.get(dir, FILE_NAME);
            String line = LocalDateTime.now() + " " + source + " " + message
                    + System.lineSeparator();
            Files.writeString(path, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Throwable ignored) {
            // Diagnostics must never affect the game.
        }
    }

    public static void resetForTests() {
        STDERR_COUNT.set(0L);
        FILE_COUNT.set(0L);
    }
}
