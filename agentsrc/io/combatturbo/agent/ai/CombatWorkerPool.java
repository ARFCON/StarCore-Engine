/*
 * Adapted from Combat Turbo's CombatWorkerPool (MIT License).
 * Reimplemented as an adapter over Galaxy Kernel's unified PerfRuntime:
 * no dedicated worker threads are created here.
 */
package io.combatturbo.agent.ai;

import java.util.function.IntConsumer;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.parallel.PerfRuntime;

/** Drop-in replacement for the upstream wave4 AI worker pool, backed by PerfRuntime. */
public final class CombatWorkerPool implements AutoCloseable {
    private static final int MAX_INDEX = Integer.MAX_VALUE - 16;
    private static final ThreadLocal<Boolean> TASK = new ThreadLocal<Boolean>();

    private final Object lock = new Object();
    private volatile boolean broken;
    private boolean running;

    public CombatWorkerPool(int workers) {
        if (workers < 1 || workers > 32) {
            throw new IllegalArgumentException("workers");
        }
    }

    public static boolean isWorkerThread() {
        return PerfRuntime.isWorkerThread();
    }

    public static boolean inParallelTask() {
        return Boolean.TRUE.equals(TASK.get());
    }

    public static int configuredWorkers() {
        return PerfRuntime.workers();
    }

    /** Frozen feature switch for the combat AI parallel lane. */
    public static boolean parallelEnabled() {
        try {
            return CompatRuntime.isFeatureEnabled(FeatureIds.COMBAT_AI_PARALLEL);
        } catch (Throwable failure) {
            return true;
        }
    }

    /** Per-item admission filter applied by CT's DualLaneGate/ParallelAiRuntime collection points. */
    public static boolean admitItem(Object item) {
        if (item == null) return true;
        try {
            return CompatRuntime.isParallelItemAllowed("combat.ai", item, item.getClass().getName());
        } catch (Throwable failure) {
            return true;
        }
    }

    public boolean run(int count, IntConsumer body) {
        validate(count, body);
        synchronized (lock) {
            if (broken || running) {
                return false;
            }
            if (count == 0) {
                return true;
            }
            running = true;
        }
        Throwable failure = null;
        try {
            if (!parallelEnabled()) {
                IntConsumer serial = wrap(body);
                for (int index = 0; index < count; index++) {
                    try {
                        serial.accept(index);
                    } catch (Throwable thrown) {
                        failure = thrown;
                        break;
                    }
                }
            } else {
                failure = PerfRuntime.forEachCatching("combat-ai", count, 1, chunkFor(count), wrap(body));
            }
        } catch (Throwable thrown) {
            failure = thrown;
        } finally {
            synchronized (lock) {
                running = false;
            }
        }
        if (failure != null) {
            broken = true;
            ParallelAiRuntime.logFailure(failure);
        }
        return !broken;
    }

    public boolean tripped() {
        return broken;
    }

    @Override
    public void close() {
        // Shared PerfRuntime is JVM-wide; closing a wave4 view must not shut it down.
    }

    private static void validate(int count, IntConsumer body) {
        if (count < 0 || count > MAX_INDEX || body == null) {
            throw new IllegalArgumentException();
        }
    }

    private static int chunkFor(int count) {
        int workers = Math.max(1, PerfRuntime.workers());
        return Math.max(1, Math.min(16, count / (workers * 8)));
    }

    private static IntConsumer wrap(IntConsumer body) {
        return index -> {
            Boolean previous = TASK.get();
            TASK.set(Boolean.TRUE);
            try {
                body.accept(index);
            } finally {
                restore(previous);
            }
        };
    }

    private static void restore(Boolean previous) {
        if (previous == null) {
            TASK.remove();
        } else {
            TASK.set(previous);
        }
    }
}
