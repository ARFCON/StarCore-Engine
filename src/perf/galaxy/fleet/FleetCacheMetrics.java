package perf.galaxy.fleet;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import perf.galaxy.config.GalaxySettings;

/** Observational counters for the fleet count/strength caches (C0-A measurement only). */
public final class FleetCacheMetrics {
    private static final boolean ENABLED = GalaxySettings.getBoolean("fleetCacheMetrics", false);
    private static final long INTERVAL_NANOS = 5_000_000_000L;
    private static final Object LOG_LOCK = new Object();
    private static volatile long nextLogNanos = System.nanoTime() + INTERVAL_NANOS;
    private static long sampleCounter;
    private static long COUNTS_CALLS;
    private static long COUNTS_HITS;
    private static long COUNTS_MISSES;
    private static long COUNTS_COMPLETED;
    private static long COUNTS_INVALIDATIONS;
    private static long OWN_CALLS;
    private static long OWN_HITS;
    private static long OTHER_CALLS;
    private static long OTHER_HITS;
    private static long STRENGTH_INVALIDATIONS;

    private FleetCacheMetrics() {
    }

    static void countsCall(boolean hit) {
        if (!ENABLED) return;
        COUNTS_CALLS++;
        if (hit) COUNTS_HITS++; else COUNTS_MISSES++;
        maybeLog();
    }

    static void countsCompleted() {
        if (!ENABLED) return;
        COUNTS_COMPLETED++;
    }

    static void countsInvalidated() {
        if (!ENABLED) return;
        COUNTS_INVALIDATIONS++;
    }

    static void ownStrengthCall(boolean hit) {
        if (!ENABLED) return;
        OWN_CALLS++;
        if (hit) OWN_HITS++;
        maybeLog();
    }

    static void otherStrengthCall(boolean hit) {
        if (!ENABLED) return;
        OTHER_CALLS++;
        if (hit) OTHER_HITS++;
        maybeLog();
    }

    static void strengthInvalidated() {
        if (!ENABLED) return;
        STRENGTH_INVALIDATIONS++;
    }

    public static String summary() {
        return "countsCalls=" + COUNTS_CALLS + " countsHits=" + COUNTS_HITS
                + " countsMisses=" + COUNTS_MISSES + " countsCompleted=" + COUNTS_COMPLETED
                + " countsInvalidations=" + COUNTS_INVALIDATIONS
                + " strengthOwnCalls=" + OWN_CALLS + " strengthOwnHits=" + OWN_HITS
                + " strengthOtherCalls=" + OTHER_CALLS + " strengthOtherHits=" + OTHER_HITS
                + " strengthInvalidations=" + STRENGTH_INVALIDATIONS;
    }

    public static void reset() {
        COUNTS_CALLS = 0; COUNTS_HITS = 0; COUNTS_MISSES = 0; COUNTS_COMPLETED = 0; COUNTS_INVALIDATIONS = 0;
        OWN_CALLS = 0; OWN_HITS = 0; OTHER_CALLS = 0; OTHER_HITS = 0; STRENGTH_INVALIDATIONS = 0;
        nextLogNanos = System.nanoTime() + INTERVAL_NANOS;
    }

    private static void maybeLog() {
        if ((sampleCounter++ & 255L) != 0L) return;
        long now = System.nanoTime();
        if (now < nextLogNanos) return;
        synchronized (LOG_LOCK) {
            if (now < nextLogNanos) return;
            nextLogNanos = now + INTERVAL_NANOS;
            String line = java.time.Instant.now().toString() + " " + summary();
            resetWindow();
            try {
                String logs = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
                Path file = Paths.get(logs, "fleet-cache-metrics.log");
                Files.write(file, (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception ignored) {
            }
        }
    }

    private static void resetWindow() {
        COUNTS_CALLS = 0; COUNTS_HITS = 0; COUNTS_MISSES = 0; COUNTS_COMPLETED = 0; COUNTS_INVALIDATIONS = 0;
        OWN_CALLS = 0; OWN_HITS = 0; OTHER_CALLS = 0; OTHER_HITS = 0; STRENGTH_INVALIDATIONS = 0;
    }
}
