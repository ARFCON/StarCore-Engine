package perf.galaxy.batch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

/** Main-thread state of one campaign frame: pending work, skip gates and stage outcomes. */
final class FrameState {
    private final EnumMap<FrameStage, List<BatchWork>> pending =
            new EnumMap<FrameStage, List<BatchWork>>(FrameStage.class);
    private final EnumMap<FrameStage, StageOutcome> outcomes =
            new EnumMap<FrameStage, StageOutcome>(FrameStage.class);
    private final EnumMap<BatchPhase, Set<Object>> gates =
            new EnumMap<BatchPhase, Set<Object>>(BatchPhase.class);
    private final EnumMap<BatchPhase, BatchWork> workPool =
            new EnumMap<BatchPhase, BatchWork>(BatchPhase.class);
    private int lastStage = -1;
    boolean executing;

    FrameState() {
    }

    void reset() {
        pending.clear();
        outcomes.clear();
        for (Set<Object> gate : gates.values()) gate.clear();
        for (BatchWork work : workPool.values()) work.release();
        lastStage = -1;
        executing = false;
    }

    int lastStage() {
        return lastStage;
    }

    void touch(final FrameStage stage) {
        if (stage.ordinal() > lastStage) {
            lastStage = stage.ordinal();
        }
    }

    BatchWork workFor(final BatchPhase phase) {
        BatchWork work = workPool.get(phase);
        if (work == null) {
            work = new BatchWork(phase);
            workPool.put(phase, work);
        }
        return work;
    }

    void addWork(final FrameStage stage, final BatchWork work) {
        List<BatchWork> works = pending.get(stage);
        if (works == null) {
            works = new ArrayList<BatchWork>(4);
            pending.put(stage, works);
        }
        works.add(work);
    }

    List<BatchWork> takePending(final FrameStage stage) {
        List<BatchWork> works = pending.remove(stage);
        return works == null ? Collections.<BatchWork>emptyList() : works;
    }

    void recordOutcome(final FrameStage stage, final StageOutcome outcome) {
        outcomes.put(stage, outcome);
    }

    StageOutcome outcome(final FrameStage stage) {
        return outcomes.get(stage);
    }

    void clearGate(final BatchPhase phase) {
        Set<Object> gate = gates.get(phase);
        if (gate != null) gate.clear();
    }

    Set<Object> gateForPublish(final BatchPhase phase) {
        Set<Object> completed = gates.get(phase);
        if (completed == null) {
            completed = newIdentitySet();
            gates.put(phase, completed);
        }
        return completed;
    }

    void addToGate(final BatchPhase phase, final Object item) {
        gateForPublish(phase).add(item);
    }

    boolean skip(final BatchPhase phase, final Object item) {
        Set<Object> completed = gates.get(phase);
        return completed != null && completed.remove(item);
    }

    static Set<Object> newIdentitySet() {
        return Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
    }
}
