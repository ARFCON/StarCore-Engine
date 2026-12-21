package perf.galaxy.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.atomic.LongAdder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import perf.galaxy.parallel.CpuTopology;
import perf.galaxy.parallel.PerfRuntime;

/**
 * Per-phase ParallelMetrics-compatible counters for unified batches. Field names, formatting and
 * the effective formula ({@code min(1, busy / (wall * workers)) * 100}) match
 * {@code perf.galaxy.parallel.ParallelMetrics}; global calls/wall count real barrier submissions,
 * while phases sharing one barrier each report that barrier wall (sum of phase wall may exceed global).
 */
public final class BatchMetrics {
    private static final BatchPhase[] PHASES = BatchPhase.values();
    private static final PhaseCounters[] COUNTERS = createCounters();
    private static final LongAdder PARALLEL_CALLS = new LongAdder();
    private static final LongAdder WALL_NANOS = new LongAdder();
    private static volatile long lastLogNanos = System.nanoTime();
    private static final Object LOG_LOCK = new Object();

    private BatchMetrics() {
    }

    private static PhaseCounters[] createCounters() {
        PhaseCounters[] counters = new PhaseCounters[PHASES.length];
        for (int index = 0; index < counters.length; index++) {
            counters[index] = new PhaseCounters();
        }
        return counters;
    }

    static void recordBatchWall(final long wallNanos) {
        PARALLEL_CALLS.increment();
        if (wallNanos > 0L) {
            WALL_NANOS.add(wallNanos);
        }
    }

    static void recordPhaseParallel(final BatchPhase phase, final long wallNanos) {
        PhaseCounters counters = COUNTERS[phase.ordinal()];
        counters.calls.increment();
        if (wallNanos > 0L) {
            counters.wallNanos.add(wallNanos);
        }
    }

    static void recordBusy(final BatchPhase phase, final long nanos) {
        if (nanos <= 0L) {
            return;
        }
        COUNTERS[phase.ordinal()].busyNanos.add(nanos);
    }

    static void recordTask(final BatchPhase phase, final int itemCount) {
        PhaseCounters counters = COUNTERS[phase.ordinal()];
        counters.tasks.increment();
        if (itemCount > 0) counters.items.add(itemCount);
    }

    static void recordSerial(final BatchPhase phase) {
        COUNTERS[phase.ordinal()].serialFallbacks.increment();
    }

    public static void maybeLog() {
        long now = System.nanoTime();
        if (now - lastLogNanos < 5_000_000_000L) return;
        synchronized (LOG_LOCK) {
            if (now - lastLogNanos < 5_000_000_000L) return;
            lastLogNanos = now;
            String line = Instant.now() + " " + summary() + System.lineSeparator();
            reset();
            try {
                Path file = Paths.get(System.getProperty("com.fs.starfarer.settings.paths.logs", "."), "galaxy-parallel-metrics.log");
                Files.write(file, line.getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception ignored) { }
        }
    }

    public static void reset() {
        PARALLEL_CALLS.reset();
        WALL_NANOS.reset();
        for (PhaseCounters counters : COUNTERS) {
            counters.reset();
        }
    }

    public static String summary() {
        return format(PerfRuntime.workers(), PerfRuntime.topology());
    }

    /** Same field layout as PerfRuntime.metricsSummary(), deterministic for a given workers/topology pair. */
    public static String format(final int workers, final CpuTopology topology) {
        long serialFallbacksTotal = 0L, tasksTotal = 0L, itemsTotal = 0L, busy = 0L;
        for (PhaseCounters counters : COUNTERS) {
            serialFallbacksTotal += counters.serialFallbacks.sum();
            tasksTotal += counters.tasks.sum();
            itemsTotal += counters.items.sum();
            busy += counters.busyNanos.sum();
        }
        long wall = WALL_NANOS.sum();
        double effective = workers <= 0 || wall <= 0L ? 0.0 : Math.min(1.0, busy / (double) (wall * workers));
        StringBuilder text = new StringBuilder();
        text.append("workers=").append(workers).append(' ').append(topology.describe())
                .append(" calls=").append(PARALLEL_CALLS.sum())
                .append(" serialFallbacks=").append(serialFallbacksTotal)
                .append(" tasks=").append(tasksTotal)
                .append(" items=").append(itemsTotal)
                .append(" workerBusyMs=").append(busy / 1_000_000.0)
                .append(" wallMs=").append(wall / 1_000_000.0)
                .append(" effectiveWorkerRatio=").append(effective * 100.0);
        appendPhases(text, workers);
        return text.toString();
    }

    private static void appendPhases(final StringBuilder text, final int workers) {
        List<BatchPhase> ordered = new ArrayList<BatchPhase>();
        Collections.addAll(ordered, PHASES);
        ordered.sort(Comparator.comparing(BatchPhase::metricName));
        text.append(" phases=[");
        boolean first = true;
        for (BatchPhase phase : ordered) {
            PhaseCounters counters = COUNTERS[phase.ordinal()];
            if (!counters.active()) {
                continue;
            }
            if (!first) {
                text.append(", ");
            }
            first = false;
            appendPhase(text, phase.metricName(), counters, workers);
        }
        text.append(']');
    }

    private static void appendPhase(final StringBuilder text, final String name, final PhaseCounters counters, final int workers) {
        long busy = counters.busyNanos.sum();
        long wall = counters.wallNanos.sum();
        double effective = workers <= 0 || wall <= 0L ? 0.0 : Math.min(1.0, busy / (double) (wall * workers));
        text.append(name).append(":calls=").append(counters.calls.sum())
                .append(",serial=").append(counters.serialFallbacks.sum())
                .append(",tasks=").append(counters.tasks.sum())
                .append(",busyMs=").append(busy / 1_000_000.0)
                .append(",wallMs=").append(wall / 1_000_000.0)
                .append(",effective=").append(effective * 100.0).append('%');
    }

    private static final class PhaseCounters {
        final LongAdder calls = new LongAdder();
        final LongAdder serialFallbacks = new LongAdder();
        final LongAdder tasks = new LongAdder();
        final LongAdder items = new LongAdder();
        final LongAdder busyNanos = new LongAdder();
        final LongAdder wallNanos = new LongAdder();

        boolean active() {
            return calls.sum() + serialFallbacks.sum() + tasks.sum() > 0L;
        }

        void reset() {
            calls.reset();
            serialFallbacks.reset();
            tasks.reset();
            items.reset();
            busyNanos.reset();
            wallNanos.reset();
        }
    }
}
