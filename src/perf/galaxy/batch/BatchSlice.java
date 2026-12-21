package perf.galaxy.batch;

/** One contiguous item range of a single phase; PerfRuntime schedules it as one task unit. */
final class BatchSlice {
    private BatchWork work;
    private int start;
    private int end;

    BatchSlice(final BatchWork work, final int start, final int end) {
        reset(work, start, end);
    }

    void reset(final BatchWork work, final int start, final int end) {
        this.work = work; this.start = start; this.end = end;
    }

    void clear() {
        this.work = null;
    }

    BatchPhase phase() {
        return work.phase();
    }

    int length() {
        return end - start;
    }

    void run() {
        work.runRange(start, end);
    }
}
