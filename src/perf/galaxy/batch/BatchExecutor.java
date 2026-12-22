package perf.galaxy.batch;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import perf.galaxy.parallel.PerfRuntime;

/** Executes every work registered on one stage in a single PerfRuntime barrier. */
final class BatchExecutor {
    private BatchExecutor() {
    }

    static StageOutcome execute(final FrameStage stage, final List<BatchWork> works, final FrameState state, final boolean nested) {
        int total = totalItems(works);
        if (total <= 0) {
            return StageOutcome.empty(stage);
        }
        if (nested || PerfRuntime.isWorkerThread() || PerfRuntime.workers() <= 1) {
            runSerial(works);
            reportWorkFailures(stage, works, "serial-");
        } else {
            runParallel(stage, works, total);
        }
        publishCompleted(state, works);
        runMainRetries(state, works);
        return StageOutcome.of(stage, outcomes(works));
    }

    private static int totalItems(final List<BatchWork> works) {
        int total = 0;
        for (BatchWork work : works) {
            total += work.size();
        }
        return total;
    }

    private static void runSerial(final List<BatchWork> works) {
        boolean[] seen = new boolean[BatchPhase.values().length];
        for (BatchWork work : works) {
            if (!seen[work.phase().ordinal()]) {
                seen[work.phase().ordinal()] = true;
                BatchMetrics.recordSerial(work.phase());
            }
        }
        for (BatchWork work : works) {
            work.runRange(0, work.size());
        }
    }

    private static void runParallel(final FrameStage stage, final List<BatchWork> works, final int total) {
        int workers = PerfRuntime.workers();
        final BatchSlice[] slices = BatchPartition.partition(works, total, workers);
        final int sliceCount = BatchPartition.lastCount();
        String label = metricLabel(stage, works);
        long started = System.nanoTime();
        try {
            Throwable failure = PerfRuntime.forEachCatching(label, sliceCount, 1, 1, index -> {
                BatchSlice slice = slices[index];
                long sliceStarted = System.nanoTime();
                slice.run();
                BatchMetrics.recordBusy(slice.phase(), System.nanoTime() - sliceStarted);
            });
            long wall = System.nanoTime() - started;
            if (failure != null) {
                for (BatchWork work : works) {
                    if (!allDone(work)) {
                        work.recordFailure(failure);
                    }
                }
            }
            reportWorkFailures(stage, works, "worker-");
            BatchMetrics.recordBatchWall(wall);
            recordPhases(works, wall, slices, sliceCount);
        } finally {
            BatchPartition.recycle(slices);
        }
    }

    private static String metricLabel(final FrameStage stage, final List<BatchWork> works) {
        BatchPhase only = works.get(0).phase();
        for (int index = 1; index < works.size(); index++) {
            if (works.get(index).phase() != only) {
                return stage.metricName();
            }
        }
        return only.metricName();
    }

    private static void reportWorkFailures(final FrameStage stage, final List<BatchWork> works, final String prefix) {
        for (BatchWork work : works) {
            Throwable failure = work.failure();
            if (failure != null) {
                BatchDiagnostics.trip(prefix + stage.metricName(), work.phase(), failure);
            }
        }
    }

    private static void recordPhases(final List<BatchWork> works, final long wallNanos, final BatchSlice[] slices, final int sliceCount) {
        boolean[] seen = new boolean[BatchPhase.values().length];
        for (BatchWork work : works) {
            if (!seen[work.phase().ordinal()]) {
                seen[work.phase().ordinal()] = true;
                BatchMetrics.recordPhaseParallel(work.phase(), wallNanos);
            }
        }
        for (int index = 0; index < sliceCount; index++) {
            BatchSlice slice = slices[index];
            BatchMetrics.recordTask(slice.phase(), slice.length());
        }
    }

    private static void publishCompleted(final FrameState state, final List<BatchWork> works) {
        for (BatchWork work : works) {
            Set<Object> completed = state.gateForPublish(work.phase());
            for (int index = 0; index < work.size(); index++) {
                if (work.isDone(index)) {
                    completed.add(work.item(index));
                }
            }
        }
    }

    private static void runMainRetries(final FrameState state, final List<BatchWork> works) {
        for (BatchWork work : works) {
            if (!work.mainRetry()) {
                continue;
            }
            for (int index = 0; index < work.size(); index++) {
                if (work.isDone(index)) {
                    continue;
                }
                try {
                    work.retry(index);
                    state.addToGate(work.phase(), work.item(index));
                } catch (Throwable failure) {
                    work.recordFailure(failure);
                    BatchDiagnostics.trip("main-retry", work.phase(), failure);
                }
            }
        }
    }

    private static List<WorkOutcome> outcomes(final List<BatchWork> works) {
        List<WorkOutcome> results = new ArrayList<WorkOutcome>(works.size());
        for (BatchWork work : works) {
            int completed = 0;
            for (int index = 0; index < work.size(); index++) {
                if (work.isDone(index)) {
                    completed++;
                }
            }
            results.add(new WorkOutcome(work, completed));
        }
        return results;
    }

    private static boolean allDone(final BatchWork work) {
        for (int index = 0; index < work.size(); index++) {
            if (!work.isDone(index)) {
                return false;
            }
        }
        return true;
    }
}
