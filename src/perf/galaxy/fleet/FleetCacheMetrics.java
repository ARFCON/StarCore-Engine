package perf.galaxy.fleet;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import perf.galaxy.config.GalaxySettings;

/** Observational counters for the fleet count/strength caches (C0-A measurement only). */
public final class FleetCacheMetrics {
    private static final boolean ENABLED = readEnabled();
    private static final long INTERVAL_NANOS = 5_000_000_000L;
    private static final long FAILURE_LOG_INTERVAL_NANOS = 5_000_000_000L;
    private static final int MAX_FAILURE_LOGS = 64;
    private static final Object LOG_LOCK = new Object();
    private static volatile long nextLogNanos = System.nanoTime() + INTERVAL_NANOS;
    private static long nextFailureLogNanos = System.nanoTime() - FAILURE_LOG_INTERVAL_NANOS;
    private static int failureLogsWritten;
    private static long suppressedFailureLogs;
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
    private static long FAILURES;
    private static long UNAVAILABLE;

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

    /** Records a caught cache failure; never throws and logs at most 64 lines per process / one per 5 s. */
    static void recordFailure(final String site, final Throwable failure) {
        FAILURES++;
        try {
            maybeLogFailure(site, failure);
        } catch (RuntimeException | LinkageError ignored) {
            // observation must never break fail-open paths
        }
    }

    /** Records a cache computation that was unavailable without necessarily throwing. */
    static void recordUnavailable(final String site) {
        UNAVAILABLE++;
    }

    static void safeFailure(final String site, final Throwable failure) {
        try {
            recordFailure(site, failure);
        } catch (Throwable ignored) {
            // observation must never break fail-open paths
        }
    }

    static void safeUnavailable(final String site) {
        try {
            recordUnavailable(site);
        } catch (Throwable ignored) {
            // observation must never break fail-open paths
        }
    }

    public static String summary() {
        return "countsCalls=" + COUNTS_CALLS + " countsHits=" + COUNTS_HITS
                + " countsMisses=" + COUNTS_MISSES + " countsCompleted=" + COUNTS_COMPLETED
                + " countsInvalidations=" + COUNTS_INVALIDATIONS
                + " strengthOwnCalls=" + OWN_CALLS + " strengthOwnHits=" + OWN_HITS
                + " strengthOtherCalls=" + OTHER_CALLS + " strengthOtherHits=" + OTHER_HITS
                + " strengthInvalidations=" + STRENGTH_INVALIDATIONS
                + " failures=" + FAILURES + " unavailable=" + UNAVAILABLE;
    }

    public static void reset() {
        COUNTS_CALLS = 0; COUNTS_HITS = 0; COUNTS_MISSES = 0; COUNTS_COMPLETED = 0; COUNTS_INVALIDATIONS = 0;
        OWN_CALLS = 0; OWN_HITS = 0; OTHER_CALLS = 0; OTHER_HITS = 0; STRENGTH_INVALIDATIONS = 0;
        FAILURES = 0; UNAVAILABLE = 0; failureLogsWritten = 0; suppressedFailureLogs = 0;
        nextLogNanos = System.nanoTime() + INTERVAL_NANOS;
        nextFailureLogNanos = System.nanoTime() - FAILURE_LOG_INTERVAL_NANOS;
    }

    private static boolean readEnabled() {
        try {
            return GalaxySettings.getBoolean("fleetCacheMetrics", false);
        } catch (RuntimeException | LinkageError failure) {
            return false;
        }
    }

    private static void maybeLogFailure(final String site, final Throwable failure) {
        synchronized (LOG_LOCK) {
            final long now = System.nanoTime();
            if (failureLogsWritten >= MAX_FAILURE_LOGS || now - nextFailureLogNanos < 0L) {
                suppressedFailureLogs++;
                return;
            }
            nextFailureLogNanos = now + FAILURE_LOG_INTERVAL_NANOS;
            failureLogsWritten++;
            final String line = java.time.Instant.now().toString() + " FAILURE site=" + safeSite(site)
                    + " exception=" + describeFailure(failure)
                    + " failures=" + FAILURES + " unavailable=" + UNAVAILABLE;
            try {
                final String logs = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
                final Path file = Paths.get(logs, "fleet-cache-metrics.log");
                Files.write(file, (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                        StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception | LinkageError ignored) {
                // bounded failure logging is best effort only
            }
        }
    }

    private static String safeSite(final String site) {
        if (site == null || site.isEmpty()) {
            return "unknown";
        }
        final int newline = site.indexOf('\n');
        return newline < 0 ? site : site.substring(0, newline);
    }

    private static String describeFailure(final Throwable failure) {
        if (failure == null) {
            return "null";
        }
        final String type = failure.getClass().getName();
        String message = failure.getMessage();
        if (message != null) {
            final int newline = message.indexOf('\n');
            if (newline >= 0) {
                message = message.substring(0, newline);
            }
            final int cr = message.indexOf('\r');
            if (cr >= 0) {
                message = message.substring(0, cr);
            }
            if (message.length() > 200) {
                message = message.substring(0, 200);
            }
        }
        return message == null || message.isEmpty() ? type : type + ": " + message;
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
            } catch (Exception | LinkageError ignored) {
            }
        }
    }

    private static void resetWindow() {
        COUNTS_CALLS = 0; COUNTS_HITS = 0; COUNTS_MISSES = 0; COUNTS_COMPLETED = 0; COUNTS_INVALIDATIONS = 0;
        OWN_CALLS = 0; OWN_HITS = 0; OTHER_CALLS = 0; OTHER_HITS = 0; STRENGTH_INVALIDATIONS = 0;
    }
}
