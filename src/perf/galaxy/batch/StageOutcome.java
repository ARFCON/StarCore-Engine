package perf.galaxy.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Result of one frame-stage commit; groups the outcomes of every phase registered on it. */
public final class StageOutcome {
    private final FrameStage stage;
    private final List<WorkOutcome> works;
    private final int totalItems;
    private final int completedItems;

    private StageOutcome(final FrameStage stage, final List<WorkOutcome> works, final int totalItems, final int completedItems) {
        this.stage = stage;
        this.works = works;
        this.totalItems = totalItems;
        this.completedItems = completedItems;
    }

    static StageOutcome empty(final FrameStage stage) {
        return new StageOutcome(stage, Collections.<WorkOutcome>emptyList(), 0, 0);
    }

    static StageOutcome of(final FrameStage stage, final List<WorkOutcome> results) {
        int total = 0;
        int completed = 0;
        for (WorkOutcome work : results) {
            total += work.itemCount();
            completed += work.completed();
        }
        return new StageOutcome(stage, Collections.unmodifiableList(new ArrayList<WorkOutcome>(results)), total, completed);
    }

    public FrameStage stage() {
        return stage;
    }

    public List<WorkOutcome> works() {
        return works;
    }

    /** First work registered for the phase, or null when the phase was not part of this stage. */
    public WorkOutcome work(final BatchPhase phase) {
        for (WorkOutcome work : works) {
            if (work.phase() == phase) {
                return work;
            }
        }
        return null;
    }

    public boolean isEmpty() {
        return works.isEmpty();
    }

    public int totalItems() {
        return totalItems;
    }

    public int completedItems() {
        return completedItems;
    }

    public int unfinishedItems() {
        return totalItems - completedItems;
    }

    public boolean failed() {
        for (WorkOutcome work : works) {
            if (work.failed()) {
                return true;
            }
        }
        return false;
    }
}
