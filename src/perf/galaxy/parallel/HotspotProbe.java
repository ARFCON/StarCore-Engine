package perf.galaxy.parallel;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

/** Lightweight plain-counter hotspot probes (no LongAdder/CAS on hot paths). */
public final class HotspotProbe {
    private static final int WORKERS = 64;
    private static long memoryEmptyCount;
    private static long contrailCalls;
    private static long contrailNanos;
    private static long contrailSkips;
    private static long mainMarketCalls;
    private static long mainMarketNanos;
    private static final long[] WORKER_MARKET_CALLS = new long[WORKERS];
    private static final long[] WORKER_MARKET_NANOS = new long[WORKERS];
    private static final long[] MANAGER_NANOS = new long[4];
    private static final long[] MANAGER_CALLS = new long[4];
    private static volatile long lastLogNanos = System.nanoTime();
    private static long sampleCounter;

    private HotspotProbe() { }

    public static void memoryEmpty() { memoryEmptyCount++; }

    public static void manager(int id, long nanos) {
        if (id < 0 || id >= MANAGER_NANOS.length) return;
        MANAGER_CALLS[id]++; MANAGER_NANOS[id] += nanos;
    }

    public static void contrail(long nanos) {
        contrailCalls++; contrailNanos += nanos; logIfDue();
    }

    public static void contrailSkipped() { contrailSkips++; }

    public static void market(long nanos) {
        int id = PerfRuntime.currentWorkerId();
        if (id >= 0) {
            if (id < WORKERS) { WORKER_MARKET_CALLS[id]++; WORKER_MARKET_NANOS[id] += nanos; }
        } else {
            mainMarketCalls++; mainMarketNanos += nanos;
        }
        logIfDue();
    }

    private static long drainCalls(int id) {
        long calls = MANAGER_CALLS[id]; MANAGER_CALLS[id] = 0; MANAGER_NANOS[id] = 0; return calls;
    }

    private static long drainMemoryEmpty() {
        long value = memoryEmptyCount; memoryEmptyCount = 0; return value;
    }

    private static long workerCalls() {
        long sum = 0; for (int i = 0; i < WORKERS; i++) { sum += WORKER_MARKET_CALLS[i]; WORKER_MARKET_CALLS[i] = 0; } return sum;
    }

    private static long workerNanos() {
        long sum = 0; for (int i = 0; i < WORKERS; i++) { sum += WORKER_MARKET_NANOS[i]; WORKER_MARKET_NANOS[i] = 0; } return sum;
    }

    private static void logIfDue() {
        if ((sampleCounter++ & 63L) != 0L) return;
        long now = System.nanoTime();
        if (now - lastLogNanos < 5_000_000_000L) return;
        synchronized (HotspotProbe.class) {
            if (now - lastLogNanos < 5_000_000_000L) return;
            lastLogNanos = now;
            String line = Instant.now()
                    + " memoryEmpty=" + drainMemoryEmpty()
                    + " contrailCalls=" + contrailCalls + " contrailMs=" + (contrailNanos / 1_000_000.0) + " contrailSkips=" + contrailSkips
                    + " marketCalls=" + mainMarketCalls + " marketMs=" + (mainMarketNanos / 1_000_000.0)
                    + " marketWorkerCalls=" + workerCalls() + " marketWorkerMs=" + (workerNanos() / 1_000_000.0)
                    + " economyMs=" + (MANAGER_NANOS[0] / 1_000_000.0) + " economyCalls=" + drainCalls(0)
                    + " peopleMs=" + (MANAGER_NANOS[1] / 1_000_000.0) + " peopleCalls=" + drainCalls(1)
                    + " factionMs=" + (MANAGER_NANOS[2] / 1_000_000.0) + " factionCalls=" + drainCalls(2)
                    + System.lineSeparator();
            contrailCalls = 0; contrailNanos = 0; contrailSkips = 0; mainMarketCalls = 0; mainMarketNanos = 0;
            try {
                Path file = Paths.get(System.getProperty("com.fs.starfarer.settings.paths.logs", "."), "hotspot-probes.log");
                Files.write(file, line.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception ignored) { }
        }
    }
}
