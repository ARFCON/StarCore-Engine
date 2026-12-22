package perf.galaxy.batch;

import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

/** One phase work list inside a stage plus its per-execution done/stop/failure state (reused). */
final class BatchWork {
    private final BatchPhase phase;
    private List<?> items;
    private IntConsumer action;
    private boolean mainRetry;
    private boolean[] done = new boolean[0];
    private int size;
    private volatile boolean stop;
    private volatile Throwable firstFailure;

    BatchWork(final BatchPhase phase) {
        this.phase = phase;
    }

    void reset(final List<?> items, final IntConsumer action, final boolean mainRetry) {
        this.items = items;
        this.action = action;
        this.mainRetry = mainRetry;
        this.size = items.size();
        if (done.length < size) done = new boolean[size];
        else Arrays.fill(done, 0, size, false);
        stop = false;
        firstFailure = null;
    }

    /** Drops frame-scoped item/closure references while keeping the pooled BatchWork object. */
    void release() {
        items = null;
        action = null;
        mainRetry = false;
        size = 0;
        stop = false;
        firstFailure = null;
    }

    boolean isReleased() {
        return items == null && action == null && size == 0;
    }

    BatchPhase phase() { return phase; }
    int size() { return size; }
    boolean mainRetry() { return mainRetry; }
    Throwable failure() { return firstFailure; }
    Object item(final int index) { return items.get(index); }
    boolean isDone(final int index) { return index >= 0 && index < size && done[index]; }

    boolean[] doneCopy() { return Arrays.copyOf(done, size); }

    /** Matches PerfRuntime.forEachCatching: first failure stops this work and skips its remaining items. */
    void runRange(final int start, final int end) {
        for (int index = start; index < end; index++) {
            if (stop) return;
            try {
                action.accept(index);
                done[index] = true;
            } catch (Throwable failure) {
                if (firstFailure == null) firstFailure = failure;
                stop = true;
            }
        }
    }

    void retry(final int index) {
        action.accept(index);
        done[index] = true;
    }

    void recordFailure(final Throwable failure) {
        if (firstFailure == null) firstFailure = failure;
    }
}
