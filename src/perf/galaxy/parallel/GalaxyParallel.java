package perf.galaxy.parallel;

import java.util.function.IntConsumer;

/** Compatibility facade over the unified PerfRuntime. */
public final class GalaxyParallel {
    private GalaxyParallel() {
    }

    public static int workers() {
        return PerfRuntime.workers();
    }

    public static int autoWorkers(int logicalProcessors) {
        return PerfRuntime.autoWorkers(logicalProcessors);
    }

    public static void forEach(int count, int minItems, IntConsumer action) {
        PerfRuntime.forEach(count, minItems, action);
    }

    public static void forEach(String phase, int count, int minItems, IntConsumer action) {
        PerfRuntime.forEach(phase, count, minItems, action);
    }

    public static String metricsSummary() {
        return PerfRuntime.metricsSummary();
    }

    public static void resetMetrics() {
        PerfRuntime.resetMetrics();
    }

    public static String topologyDescription() {
        return PerfRuntime.topology().describe();
    }
}
