package perf.galaxy.parallel;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.IntConsumer;
import perf.galaxy.config.GalaxySettings;
import perf.galaxy.compat.CompatRuntime;

/** Unified adaptive parked-worker pool with explicit chunks and per-phase occupancy metrics. */
public final class PerfRuntime {
    private static final int RESERVED_CORES = 1;
    private static final int MAX_WORKERS = Math.max(1, GalaxySettings.getInt("maxWorkers", 24));
    private static final int DEFAULT_MIN_ITEMS = Math.max(1, GalaxySettings.getInt("minParallelItems", 256));
    private static final int MIN_CHUNK = 1;
    private static final int MAX_CHUNK = 256;
    private static final AtomicInteger THREAD_SEQUENCE = new AtomicInteger();
    private static final CpuTopology TOPOLOGY = CpuTopology.detect();
    private static final int WORKERS = resolveWorkers();
    private static final WorkerPool POOL = createPool(WORKERS);
    private static final ParallelMetrics METRICS = new ParallelMetrics();
    private static final boolean METRICS_LOG = GalaxySettings.getBoolean("parallelMetrics", false);
    private static final long METRICS_INTERVAL_NANOS = 5_000_000_000L;
    private static final Object METRICS_LOG_LOCK = new Object();
    private static final ConcurrentLinkedQueue<ChunkTask> TASK_POOL = new ConcurrentLinkedQueue<ChunkTask>();
    private static final AtomicInteger REMAINING = new AtomicInteger();
    private static final AtomicReference<Throwable> ERROR = new AtomicReference<Throwable>();
    private static volatile Throwable CATCH_ERROR;
    private static volatile boolean CATCH_STOP;
    private static volatile boolean CATCH_ACTIVE;
    private static volatile boolean MAIN_IN_RUN;
    private static final Object WAIT_LOCK = new Object();
    private static volatile long lastMetricsLogNanos = System.nanoTime();

    private PerfRuntime() {
    }

    public static int workers() {
        return WORKERS;
    }

    public static int maxWorkers() {
        return MAX_WORKERS;
    }

    public static CpuTopology topology() {
        return TOPOLOGY;
    }

    /** Heavy-scene policy: use logical-1 (main/GC reserve=1), capped by maxWorkers. */
    public static int autoWorkers(int logicalProcessors) {
        int available = Math.max(1, logicalProcessors - RESERVED_CORES);
        return Math.max(1, Math.min(MAX_WORKERS, available));
    }

    public static int defaultMinItems() {
        return DEFAULT_MIN_ITEMS;
    }

    public static void forEach(int count, int minItems, IntConsumer action) {
        forEach("general", count, minItems, action);
    }

    /** Named phase for per-phase occupancy metrics. */
    public static void forEach(String phase, int count, int minItems, IntConsumer action) {
        if (count <= 0) return;
        int threshold = Math.max(1, minItems);
        if (WORKERS <= 1 || POOL == null || count < threshold || compatYieldsParallel(phase)) {
            METRICS.recordSerialCall(phase);
            runSerial(0, count, action);
            return;
        }
        int chunk = chunkSize(count, WORKERS);
        if (chunk >= count) {
            METRICS.recordSerialCall(phase);
            runSerial(0, count, action);
            return;
        }
        runParallel(phase, action, count, chunk);
    }

    /** Runs count items with an explicit chunk hint; count >= minItems always submits to the pool. */
    public static void forEach(int count, int minItems, int chunkHint, IntConsumer action) {
        forEach("general", count, minItems, chunkHint, action);
    }

    public static void forEach(String phase, int count, int minItems, int chunkHint, IntConsumer action) {
        if (count <= 0) return;
        int threshold = Math.max(1, minItems);
        if (WORKERS <= 1 || POOL == null || count < threshold) {
            METRICS.recordSerialCall(phase);
            runSerial(0, count, action);
            return;
        }
        int minChunk = Math.max(1, (int) Math.ceil(count / (double) Math.max(1, WORKERS * 2)));
        int chunk = Math.max(minChunk, Math.max(1, Math.min(MAX_CHUNK, chunkHint)));
        if (chunk >= count) chunk = Math.max(1, (count + 1) / 2);
        runParallel(phase, action, count, chunk);
    }

    /** AI-safe parallel loop: first failure stops new chunks and is returned instead of thrown. */
    public static Throwable forEachCatching(int count, int minItems, int chunkHint, IntConsumer action) {
        return forEachCatching("general", count, minItems, chunkHint, action);
    }

    public static Throwable forEachCatching(String phase, int count, int minItems, int chunkHint, IntConsumer action) {
        if (count <= 0) return null;
        if (isWorkerThread() || CATCH_ACTIVE) {
            Throwable first = null;
            for (int index = 0; index < count; index++) {
                try { action.accept(index); }
                catch (Throwable failure) { first = failure; break; }
            }
            return first;
        }
        CATCH_ACTIVE = true;
        CATCH_ERROR = null; CATCH_STOP = false;
        try {
        return forEachCatchingMain(phase, count, minItems, chunkHint, action);
        } finally { CATCH_ACTIVE = false; }
    }

    private static Throwable forEachCatchingMain(String phase, int count, int minItems, int chunkHint, IntConsumer action) {
        CATCH_ERROR = null; CATCH_STOP = false;
        final IntConsumer guarded = index -> {
            if (CATCH_STOP) return;
            try { action.accept(index); }
            catch (Throwable failure) {
                if (CATCH_ERROR == null) CATCH_ERROR = failure;
                CATCH_STOP = true;
            }
        };
        int threshold = Math.max(1, minItems);
        if (WORKERS <= 1 || POOL == null || count < threshold || compatYieldsParallel(phase)) {
            METRICS.recordSerialCall(phase);
            runSerial(0, count, guarded);
            return CATCH_ERROR;
        }
        int minChunk = Math.max(1, (int) Math.ceil(count / (double) Math.max(1, WORKERS * 2)));
        int chunk = Math.max(minChunk, Math.max(1, Math.min(MAX_CHUNK, chunkHint)));
        if (chunk >= count) chunk = Math.max(1, (count + 1) / 2);
        try { runParallel(phase, guarded, count, chunk); }
        catch (Throwable failure) { if (CATCH_ERROR == null) CATCH_ERROR = failure; }
        return CATCH_ERROR;
    }

    /** Feature yields requested by active mods force the serial path on the main thread. */
    private static boolean compatYieldsParallel(String phase) {
        try {
            String name = phase == null ? "" : phase;
            if ("combat-ai".equals(name)) {
                return CompatRuntime.isYielded("combat.ai.parallel");
            }
            if (CompatRuntime.isCampaignParallelYielded()) return true;
            if (CompatRuntime.isMarketParallelYielded()
                    && (name.contains("market") || name.contains("commodity"))) return true;
            return false;
        } catch (Throwable failure) {
            return false;
        }
    }

    private static void runParallel(String phase, IntConsumer action, int count, int chunk) {
        if (isWorkerThread() || MAIN_IN_RUN) { runSerial(0, count, action); return; }
        MAIN_IN_RUN = true;
        try {
        long started = System.nanoTime();
        int tasks = (count + chunk - 1) / chunk;
        int submitted = tasks > 1 ? tasks - 1 : 0;
        ERROR.set(null);
        REMAINING.set(submitted);
        for (int task = 0; task < submitted; task++) {
            int start = task * chunk;
            int end = Math.min(count, start + chunk);
            POOL.submit(acquireChunk(phase, action, start, end));
        }
        int mainStart = submitted * chunk;
        if (mainStart < count) runChunk(phase, action, mainStart, count);
        if (submitted > 0) awaitCompletion();
        METRICS.recordParallelCall(phase, System.nanoTime() - started);
        maybeLogMetrics();
        Throwable failure = ERROR.get();
        if (failure != null) rethrow(failure);
        } finally { MAIN_IN_RUN = false; }
    }

    private static ChunkTask acquireChunk(String phase, IntConsumer action, int start, int end) {
        ChunkTask task = TASK_POOL.poll();
        if (task == null) task = new ChunkTask();
        task.reset(phase, action, start, end);
        return task;
    }

    private static void runChunk(String phase, IntConsumer action, int start, int end) {
        try {
            long chunkStart = System.nanoTime();
            for (int index = start; index < end; index++) action.accept(index);
            METRICS.recordChunk(phase, System.nanoTime() - chunkStart, end - start);
        } catch (Throwable failure) {
            ERROR.compareAndSet(null, failure);
        }
    }

    private static void awaitCompletion() {
        synchronized (WAIT_LOCK) {
            while (REMAINING.get() > 0) {
                try { WAIT_LOCK.wait(); }
                catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("parallel phase interrupted", interrupted);
                }
            }
        }
    }

    private static void completeSubmission() {
        if (REMAINING.decrementAndGet() == 0) {
            synchronized (WAIT_LOCK) { WAIT_LOCK.notifyAll(); }
        }
    }

    public static int currentWorkerId() {
        Thread thread = Thread.currentThread();
        return thread instanceof Worker ? ((Worker) thread).id : -1;
    }

    private static void rethrow(Throwable failure) {
        if (failure instanceof RuntimeException) throw (RuntimeException) failure;
        if (failure instanceof Error) throw (Error) failure;
        throw new RuntimeException(failure);
    }

    public static boolean isWorkerThread() {
        return Thread.currentThread() instanceof Worker;
    }

    private static void maybeLogMetrics() {
        if (!METRICS_LOG) return;
        long now = System.nanoTime();
        if (now - lastMetricsLogNanos < METRICS_INTERVAL_NANOS) return;
        synchronized (METRICS_LOG_LOCK) {
            if (now - lastMetricsLogNanos < METRICS_INTERVAL_NANOS) return;
            lastMetricsLogNanos = now;
            String line = java.time.Instant.now().toString() + " " + METRICS.summary(WORKERS, TOPOLOGY);
            METRICS.reset();
            try {
                String logs = System.getProperty("com.fs.starfarer.settings.paths.logs", ".");
                Path file = Paths.get(logs, "galaxy-parallel-metrics.log");
                Files.write(file, (line + System.lineSeparator()).getBytes(StandardCharsets.UTF_8), StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (Exception ignored) { }
        }
    }

    public static String metricsSummary() {
        return METRICS.summary(WORKERS, TOPOLOGY);
    }

    public static void resetMetrics() {
        METRICS.reset();
    }

    public static int chunkSize(int count, int workers) {
        int targetTasks = Math.max(1, workers * 4);
        int chunk = Math.max(1, (int) Math.ceil(count / (double) targetTasks));
        chunk = Math.max(MIN_CHUNK, Math.min(MAX_CHUNK, chunk));
        if (chunk >= count && count > 1) chunk = Math.max(1, (count + 1) / 2);
        return chunk;
    }

    private static int resolveWorkers() {
        String configured = GalaxySettings.get("parallelThreads");
        if (configured != null && !"auto".equalsIgnoreCase(configured.trim())) {
            try {
                int override = Integer.parseInt(configured.trim());
                if (override > 0) return Math.max(1, Math.min(MAX_WORKERS, override));
            } catch (NumberFormatException ignored) { }
        }
        return autoWorkers(TOPOLOGY.logical());
    }

    private static WorkerPool createPool(int workers) {
        return workers <= 1 ? null : new WorkerPool(workers);
    }

    private static void runSerial(int start, int end, IntConsumer action) {
        for (int index = start; index < end; index++) action.accept(index);
    }

    private static final class ChunkTask implements Runnable {
        private String phase;
        private IntConsumer action;
        private int start;
        private int end;

        ChunkTask() { }

        void reset(String phase, IntConsumer action, int start, int end) {
            this.phase = phase; this.action = action; this.start = start; this.end = end;
        }

        @Override public void run() {
            try {
                long started = System.nanoTime();
                for (int index = start; index < end; index++) action.accept(index);
                METRICS.recordChunk(phase, System.nanoTime() - started, end - start);
            } catch (Throwable failure) {
                ERROR.compareAndSet(null, failure);
            } finally {
                phase = null; action = null;
                completeSubmission();
                TASK_POOL.offer(this);
            }
        }
    }

    private static final class Worker extends Thread {
        private final WorkerPool pool;
        final int id;
        Worker(WorkerPool pool, int id) {
            super("GalaxyParallel-" + id);
            this.pool = pool;
            this.id = id;
            setDaemon(true);
        }

        @Override public void run() {
            for (;;) {
                Runnable task;
                try { task = pool.queue.take(); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
                try { task.run(); } catch (Throwable ignored) { }
            }
        }
    }

    private static final class WorkerPool {
        private final BlockingQueue<Runnable> queue = new LinkedBlockingQueue<Runnable>();
        private final Worker[] threads;

        WorkerPool(int workers) {
            threads = new Worker[workers];
            for (int i = 0; i < workers; i++) {
                threads[i] = new Worker(this, THREAD_SEQUENCE.getAndIncrement());
                threads[i].start();
            }
        }

        void submit(Runnable task) {
            queue.offer(task);
        }
    }
}
