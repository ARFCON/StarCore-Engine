package perf.galaxy.assets;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/** Off-main-thread hook used by prefetch/eviction and background warming; implementations must not block callers. */
public interface AsyncAssetExecutor {
    boolean submit(Runnable task);

    void close();

    /** Daemon worker pool default; submit never waits for the task. */
    final class Background implements AsyncAssetExecutor {
        private final ExecutorService pool;

        public Background() {
            this(1);
        }

        public Background(int workers) {
            if (workers < 1 || workers > 4) {
                throw new IllegalArgumentException("workers must be 1..4");
            }
            final AtomicInteger counter = new AtomicInteger();
            ThreadFactory factory = task -> {
                Thread thread = new Thread(task, "starcore-asset-worker-" + counter.incrementAndGet());
                thread.setDaemon(true);
                return thread;
            };
            this.pool = Executors.newFixedThreadPool(workers, factory);
        }

        @Override
        public boolean submit(Runnable task) {
            if (task == null) {
                return false;
            }
            try {
                pool.execute(task);
                return true;
            } catch (RejectedExecutionException failure) {
                return false;
            }
        }

        @Override
        public void close() {
            pool.shutdownNow();
        }
    }
}
