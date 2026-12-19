package perf.galaxy.parallel;

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ForkJoinWorkerThread;
import java.util.concurrent.RecursiveAction;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.IntConsumer;
import perf.galaxy.config.GalaxySettings;

/** Bounded daemon worker pool with automatic core detection and serial fallback. */
public final class GalaxyParallel {
    private static final int MAX_WORKERS = GalaxySettings.getInt("maxWorkers", 64);
    private static final int RESERVED_CORES = 0;
    private static final int WORKER_PERCENT = 100;
    private static final int GRANULARITY = 4;
    private static final AtomicInteger THREAD_SEQUENCE = new AtomicInteger();
    private static final int WORKERS = resolveWorkers();
    private static final ForkJoinPool POOL = createPool(WORKERS);

    private GalaxyParallel() {
    }

    public static int workers() {
        return WORKERS;
    }

    public static int autoWorkers(int logicalProcessors) {
        int available = Math.max(1, logicalProcessors - RESERVED_CORES);
        int scaled = Math.max(1, (int) Math.ceil(logicalProcessors * WORKER_PERCENT / 100.0));
        return Math.max(1, Math.min(MAX_WORKERS, Math.min(available, scaled)));
    }

    public static void forEach(int count, int minItems, IntConsumer action) {
        if (count <= 0) {
            return;
        }
        if (WORKERS <= 1 || POOL == null || count < Math.max(1, minItems)) {
            runSerial(0, count, action);
            return;
        }
        POOL.invoke(new RangeTask(action, 0, count));
    }

    private static int resolveWorkers() {
        String configured = GalaxySettings.get("parallelThreads");
        if (configured != null && !"auto".equalsIgnoreCase(configured.trim())) {
            try {
                int override = Integer.parseInt(configured.trim());
                if (override > 0) {
                    return Math.max(1, Math.min(MAX_WORKERS, override));
                }
            } catch (NumberFormatException ignored) {
                // fall through to auto policy
            }
        }
        return autoWorkers(Runtime.getRuntime().availableProcessors());
    }

    private static ForkJoinPool createPool(int workers) {
        if (workers <= 1) {
            return null;
        }
        return new ForkJoinPool(workers, pool -> {
            ForkJoinWorkerThread thread = ForkJoinPool.defaultForkJoinWorkerThreadFactory.newThread(pool);
            thread.setName("GalaxyParallel-" + THREAD_SEQUENCE.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        }, null, false);
    }

    private static void runSerial(int start, int end, IntConsumer action) {
        for (int index = start; index < end; index++) {
            action.accept(index);
        }
    }

    private static final class RangeTask extends RecursiveAction {
        private static final long serialVersionUID = 1L;
        private final transient IntConsumer action;
        private final int start;
        private final int end;

        RangeTask(IntConsumer action, int start, int end) {
            this.action = action;
            this.start = start;
            this.end = end;
        }

        @Override
        protected void compute() {
            int length = end - start;
            if (length <= GRANULARITY) {
                runSerial(start, end, action);
                return;
            }
            int middle = (start + end) >>> 1;
            invokeAll(new RangeTask(action, start, middle), new RangeTask(action, middle, end));
        }
    }
}
