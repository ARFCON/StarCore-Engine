package perf.galaxy.batch;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import perf.galaxy.test.TestRunner;

public final class BatchReuseTest {
    private BatchReuseTest() { }

    public static void register(final TestRunner runner) {
        runner.run("batch partition: reuse across varying work counts", BatchReuseTest::partitionReuse);
        runner.run("batch work: reset clears done and outcome snapshots stay immutable", BatchReuseTest::workSnapshot);
        runner.run("batch partition: pool integrity across shrinking targets", BatchReuseTest::poolIntegrity);
        runner.run("frame state: gate set and work pool reused", BatchReuseTest::gateAndWorkPool);
        runner.run("frame state: gate skips identity once and clearGate resets", BatchReuseTest::gateSkipIdentity);
        runner.run("batch work: failure stops work and keeps unfinished done false", BatchReuseTest::failureStops);
    }

    private static void partitionReuse() {
        BatchWork a = new BatchWork(BatchPhase.PEOPLE);
        BatchWork b = new BatchWork(BatchPhase.FACTION);
        BatchWork c = new BatchWork(BatchPhase.ENTITY);
        BatchWork d = new BatchWork(BatchPhase.FLEET);
        a.reset(list(10), i -> { }, false);
        b.reset(list(5), i -> { }, false);
        c.reset(list(7), i -> { }, false);
        d.reset(list(3), i -> { }, false);
        BatchSlice[] many = BatchPartition.partition(Arrays.asList(a, b, c, d), 25, 19);
        check(BatchPartition.lastCount() > 0, "many slices");
        BatchSlice[] few = BatchPartition.partition(Arrays.asList(a, b), 15, 19);
        check(BatchPartition.lastCount() > 0, "few slices");
        check(BatchPartition.lastCount() <= 15, "slice count bounded");
        BatchPartition.recycle(many);
        BatchPartition.recycle(few);
    }

    private static void failureStops() {
        BatchWork work = new BatchWork(BatchPhase.PEOPLE);
        work.reset(list(5), index -> { if (index == 2) throw new IllegalStateException("boom"); }, false);
        work.runRange(0, 5);
        check(work.failure() instanceof IllegalStateException, "failure");
        check(work.isDone(0) && work.isDone(1), "before failure done");
        check(!work.isDone(2) && !work.isDone(3) && !work.isDone(4), "failure stops remaining");
        work.reset(list(2), index -> { }, false);
        check(work.failure() == null && work.isDone(0) == false, "reset after failure");
    }

    private static void gateSkipIdentity() {
        FrameState state = new FrameState();
        String a = new String("alpha");
        String b = new String("alpha");
        state.addToGate(BatchPhase.PEOPLE, a);
        check(state.skip(BatchPhase.PEOPLE, a), "a skip first");
        check(!state.skip(BatchPhase.PEOPLE, a), "a removed once");
        check(!state.skip(BatchPhase.PEOPLE, b), "identity only");
        state.addToGate(BatchPhase.PEOPLE, b);
        state.clearGate(BatchPhase.PEOPLE);
        check(!state.skip(BatchPhase.PEOPLE, b), "clearGate");
    }

    private static void gateAndWorkPool() {
        FrameState state = new FrameState();
        java.util.Set<Object> gate = state.gateForPublish(BatchPhase.PEOPLE);
        gate.add("alpha");
        BatchWork first = state.workFor(BatchPhase.PEOPLE);
        first.reset(list(2), index -> { }, false);
        state.reset();
        java.util.Set<Object> reused = state.gateForPublish(BatchPhase.PEOPLE);
        check(gate == reused, "gate set not reused");
        check(reused.isEmpty(), "gate set not cleared on reset");
        check(first.isReleased(), "work pool retained frame items/action after reset");
        BatchWork second = state.workFor(BatchPhase.PEOPLE);
        check(first == second, "work pool not reused");
    }

    private static void poolIntegrity() {
        BatchWork a = new BatchWork(BatchPhase.PEOPLE);
        BatchWork b = new BatchWork(BatchPhase.FACTION);
        BatchWork c = new BatchWork(BatchPhase.ENTITY);
        BatchWork d = new BatchWork(BatchPhase.FLEET);
        a.reset(list(10), i -> { }, false);
        b.reset(list(5), i -> { }, false);
        c.reset(list(7), i -> { }, false);
        d.reset(list(3), i -> { }, false);
        BatchSlice[] many = BatchPartition.partition(Arrays.asList(a, b, c, d), 25, 19);
        BatchPartition.recycle(many);
        BatchSlice[] small = BatchPartition.partition(Arrays.asList(a), 1, 19);
        BatchPartition.recycle(small);
        BatchSlice[] next = BatchPartition.partition(Arrays.asList(a, b, c, d), 25, 19);
        int count = BatchPartition.lastCount();
        java.util.IdentityHashMap<BatchSlice, Boolean> seen = new java.util.IdentityHashMap<BatchSlice, Boolean>();
        for (int i = 0; i < count; i++) {
            check(seen.put(next[i], Boolean.TRUE) == null, "slice reused twice in one partition");
        }
        BatchPartition.recycle(next);
    }

    private static void workSnapshot() {
        BatchWork work = new BatchWork(BatchPhase.PEOPLE);
        work.reset(list(3), i -> { }, false);
        work.runRange(0, 3);
        WorkOutcome outcome = new WorkOutcome(work, 3);
        work.reset(list(1), i -> { }, false);
        check(outcome.itemCount() == 3, "snapshot size");
        check(outcome.completed() == 3, "snapshot completed");
        check(outcome.isCompleted(2), "snapshot done[2]");
        check(!work.isDone(2), "reused work cleared done");
    }

    private static List<Integer> list(final int size) {
        List<Integer> result = new ArrayList<Integer>(size);
        for (int i = 0; i < size; i++) result.add(i);
        return result;
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
