package perf.galaxy.parallel;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.LongAdder;

/** Lock-free, low-overhead counters for useful parallel work diagnostics. */
public final class ParallelMetrics {
    private final ConcurrentHashMap<String, PhaseCounters> phases = new ConcurrentHashMap<String, PhaseCounters>();

    private PhaseCounters phase(String phase) {
        String key = phase == null || phase.isEmpty() ? "general" : phase;
        PhaseCounters counters = phases.get(key);
        if (counters == null) {
            PhaseCounters created = new PhaseCounters();
            PhaseCounters previous = phases.putIfAbsent(key, created);
            counters = previous == null ? created : previous;
        }
        return counters;
    }

    void recordChunk(String phase, long elapsedNanos, int itemCount) {
        PhaseCounters counters = phase(phase);
        counters.chunks.increment();
        counters.items.add(itemCount);
        if (elapsedNanos > 0L) counters.busyNanos.add(elapsedNanos);
    }

    void recordParallelCall(String phase, long wallNanos) {
        PhaseCounters counters = phase(phase);
        counters.calls.increment();
        if (wallNanos > 0L) counters.wallNanos.add(wallNanos);
    }

    void recordSerialCall(String phase) {
        phase(phase).serialFallbacks.increment();
    }

    public void reset() {
        phases.clear();
    }

    public String summary(int workers, CpuTopology topology) {
        long parallelCallsTotal = 0L, serialFallbacksTotal = 0L, chunksTotal = 0L, itemsTotal = 0L;
        long busy = 0L, wall = 0L;
        for (PhaseCounters counters : phases.values()) {
            parallelCallsTotal += counters.calls.sum();
            serialFallbacksTotal += counters.serialFallbacks.sum();
            chunksTotal += counters.chunks.sum();
            itemsTotal += counters.items.sum();
            busy += counters.busyNanos.sum();
            wall += counters.wallNanos.sum();
        }
        double effective = workers <= 0 || wall <= 0L ? 0.0 : Math.min(1.0, busy / (double) (wall * workers));
        StringBuilder text = new StringBuilder();
        text.append("workers=").append(workers).append(' ').append(topology.describe())
                .append(" calls=").append(parallelCallsTotal).append(" serialFallbacks=").append(serialFallbacksTotal)
                .append(" tasks=").append(chunksTotal).append(" items=").append(itemsTotal)
                .append(" workerBusyMs=").append(busy / 1_000_000.0).append(" wallMs=").append(wall / 1_000_000.0)
                .append(" effectiveWorkerRatio=").append(effective * 100.0);
        if (!phases.isEmpty()) {
            List<String> names = new ArrayList<String>(phases.keySet());
            Collections.sort(names);
            text.append(" phases=[");
            for (int i = 0; i < names.size(); i++) {
                if (i > 0) text.append(", ");
                PhaseCounters counters = phases.get(names.get(i));
                long phaseBusy = counters.busyNanos.sum();
                long phaseWall = counters.wallNanos.sum();
                double phaseEffective = workers <= 0 || phaseWall <= 0L ? 0.0 : Math.min(1.0, phaseBusy / (double) (phaseWall * workers));
                text.append(names.get(i)).append(":calls=").append(counters.calls.sum())
                        .append(",serial=").append(counters.serialFallbacks.sum())
                        .append(",tasks=").append(counters.chunks.sum())
                        .append(",busyMs=").append(phaseBusy / 1_000_000.0)
                        .append(",wallMs=").append(phaseWall / 1_000_000.0)
                        .append(",effective=").append(phaseEffective * 100.0);
            }
            text.append(']');
        }
        return text.toString();
    }

    private static final class PhaseCounters {
        final LongAdder calls = new LongAdder();
        final LongAdder serialFallbacks = new LongAdder();
        final LongAdder chunks = new LongAdder();
        final LongAdder items = new LongAdder();
        final LongAdder busyNanos = new LongAdder();
        final LongAdder wallNanos = new LongAdder();
    }
}
