package perf.galaxy.test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import perf.galaxy.diag.ShadowLog;

public final class ShadowLogTest {
    private static final String LOGS_PROPERTY = "com.fs.starfarer.settings.paths.logs";

    private ShadowLogTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("shadow log: writes mismatch file", ShadowLogTest::writesMismatchFile);
    }

    private static void writesMismatchFile() {
        String previous = System.getProperty(LOGS_PROPERTY);
        Path directory = null;
        try {
            directory = Files.createTempDirectory("galaxy-shadow-log-");
            System.setProperty(LOGS_PROPERTY, directory.toString());
            ShadowLog.resetForTests();
            ShadowLog.mismatch("unit-test", "id=Alpha fast=null reference=Alpha");
            Path file = directory.resolve("galaxy-index-shadow.log");
            check(Files.exists(file), "shadow log file was not created");
            String text = Files.readString(file);
            check(text.contains("unit-test") && text.contains("id=Alpha"),
                    "shadow log content missing expected fields");
        } catch (IOException failure) {
            throw new AssertionError(failure);
        } finally {
            restoreProperty(previous);
            cleanup(directory);
        }
    }

    private static void restoreProperty(String previous) {
        if (previous == null) {
            System.clearProperty(LOGS_PROPERTY);
        } else {
            System.setProperty(LOGS_PROPERTY, previous);
        }
    }

    private static void cleanup(Path directory) {
        if (directory == null) {
            return;
        }
        try {
            Files.deleteIfExists(directory.resolve("galaxy-index-shadow.log"));
            Files.deleteIfExists(directory);
        } catch (IOException ignored) {
            // Temporary test directory cleanup is best-effort.
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
