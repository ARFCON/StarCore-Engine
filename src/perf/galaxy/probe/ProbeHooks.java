package perf.galaxy.probe;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Side-effect-free counters used by optional probe instrumentation. */
public final class ProbeHooks {
    private static final ConcurrentHashMap<String, LongAdder> COUNTERS = new ConcurrentHashMap<String, LongAdder>();

    private ProbeHooks() {
    }

    public static void enter(String label) {
        try {
            COUNTERS.computeIfAbsent(label, key -> new LongAdder()).increment();
        } catch (Throwable ignored) {
            // Probe hooks must never affect the game.
        }
    }

    public static long count(String label) {
        LongAdder counter = COUNTERS.get(label);
        return counter == null ? 0L : counter.sum();
    }

    public static void reset() {
        COUNTERS.clear();
    }
}
