package perf.galaxy.batch;

/** Immutable result of one registered phase work after a stage commit. */
public final class WorkOutcome {
    private final BatchPhase phase;
    private final int itemCount;
    private final int completed;
    private final boolean[] done;
    private final Throwable failure;

    WorkOutcome(final BatchWork work, final int completed) {
        this.phase = work.phase();
        this.itemCount = work.size();
        this.completed = completed;
        this.done = work.doneCopy();
        this.failure = work.failure();
    }

    public BatchPhase phase() { return phase; }
    public int itemCount() { return itemCount; }
    public int completed() { return completed; }
    public int unfinished() { return itemCount - completed; }
    public boolean isCompleted(final int index) { return index >= 0 && index < done.length && done[index]; }
    public boolean failed() { return failure != null; }
    public Throwable firstFailure() { return failure; }
}
