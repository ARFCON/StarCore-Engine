package perf.galaxy.batch;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.parallel.PerfRuntime;
import perf.galaxy.test.TestRunner;

/** W4 offline regression coverage for frameBatch=false, workPool retention, R2 and R3. */
public final class W4BatchDefectTest {
    private W4BatchDefectTest() { }

    public static void register(final TestRunner runner) {
        runner.run("w4 batch: frameBatch=false is a hard no-op and true resumes cleanly", W4BatchDefectTest::frameBatchOff);
        runner.run("w4 batch: begin resets stale pending work while frameBatch is off", W4BatchDefectTest::resetWhileOff);
        runner.run("w4 batch: FrameState.reset releases pooled items/action", W4BatchDefectTest::workPoolRelease);
        runner.run("w4 batch: main-retry failure is not added to gate", W4BatchDefectTest::mainRetryFailureNoGate);
        runner.run("w4 batch: successful main retry still gates completed items", W4BatchDefectTest::mainRetrySuccessGates);
        runner.run("w4 batch: worker/serial item exception trips BatchDiagnostics", W4BatchDefectTest::workerFailureTrips);
    }

    private static void frameBatchOff() {
        String old = System.getProperty("starsector.galaxy.frameBatch");
        try {
            System.setProperty("starsector.galaxy.frameBatch", "false");
            check(!FrameBatch.enabled(), "frameBatch should be disabled");
            AtomicInteger calls = new AtomicInteger();
            FrameBatch.begin();
            FrameBatch.add(FrameStage.PEOPLE, BatchPhase.PEOPLE, Arrays.asList("a", "b"), index -> calls.incrementAndGet());
            StageOutcome off = FrameBatch.commit(FrameStage.PEOPLE);
            check(off.isEmpty() && off.totalItems() == 0, "off commit must be empty");
            check(calls.get() == 0, "off commit must not run actions");
            check(!FrameBatch.skipPreAdvanced(BatchPhase.PEOPLE, "a"), "off skip must be false");
            check(FrameBatch.outcome(FrameStage.PEOPLE) == null, "off outcome must be null");

            System.setProperty("starsector.galaxy.frameBatch", "true");
            FrameBatch.begin();
            FrameBatch.add(FrameStage.ECONOMY, BatchPhase.COMMODITY, Collections.singletonList("x"), index -> calls.incrementAndGet());
            StageOutcome on = FrameBatch.commit(FrameStage.ECONOMY);
            check(on.totalItems() == 1 && on.completedItems() == 1, "on commit runs work");
            check(calls.get() == 1, "on action ran once");
            check(FrameBatch.skipPreAdvanced(BatchPhase.COMMODITY, "x"), "on gate published");
        } finally {
            restore("starsector.galaxy.frameBatch", old);
        }
    }

    private static void resetWhileOff() {
        String old = System.getProperty("starsector.galaxy.frameBatch");
        try {
            System.setProperty("starsector.galaxy.frameBatch", "true");
            AtomicInteger calls = new AtomicInteger();
            FrameBatch.begin();
            FrameBatch.add(FrameStage.FACTION, BatchPhase.FACTION, Collections.singletonList("stale"), index -> calls.incrementAndGet());
            System.setProperty("starsector.galaxy.frameBatch", "false");
            FrameBatch.begin();
            System.setProperty("starsector.galaxy.frameBatch", "true");
            FrameBatch.begin();
            StageOutcome outcome = FrameBatch.commit(FrameStage.FACTION);
            check(calls.get() == 0 && outcome.isEmpty(), "stale pending work must be dropped by begin/off");
        } finally {
            restore("starsector.galaxy.frameBatch", old);
        }
    }

    private static void workPoolRelease() {
        FrameState state = new FrameState();
        BatchWork work = state.workFor(BatchPhase.PEOPLE);
        work.reset(Arrays.asList("a", "b"), index -> { }, false);
        check(!work.isReleased(), "active work should hold frame refs");
        state.reset();
        check(work.isReleased() && work.size() == 0 && work.failure() == null, "reset must release items/action");
        check(state.workFor(BatchPhase.PEOPLE) == work, "pooled BatchWork instance should be reused");
    }

    private static void mainRetryFailureNoGate() {
        withQuietDiagnostics(() -> {
            FrameState state = new FrameState();
            List<String> items = Arrays.asList("a", "b");
            BatchWork work = new BatchWork(BatchPhase.FLEET);
            work.reset(items, index -> { throw new IllegalStateException("retry-fail-" + index); }, true);
            BatchExecutor.execute(FrameStage.CURRENT_LOCATION, Collections.singletonList(work), state, true);
            check(!work.isDone(0) && !work.isDone(1), "failed retry items stay undone");
            check(!state.skip(BatchPhase.FLEET, items.get(0)), "failed main-retry item must not gate item0");
            check(!state.skip(BatchPhase.FLEET, items.get(1)), "failed main-retry item must not gate item1");
            check(work.failure() != null, "failure recorded on work");
            check(BatchDiagnostics.isTripped(BatchPhase.FLEET), "failure trips phase");
        });
    }

    private static void mainRetrySuccessGates() {
        withQuietDiagnostics(() -> {
            FrameState state = new FrameState();
            List<String> items = Arrays.asList("a", "b");
            AtomicInteger firstAttempt = new AtomicInteger();
            BatchWork work = new BatchWork(BatchPhase.FLEET);
            work.reset(items, index -> {
                if (index == 0 && firstAttempt.getAndIncrement() == 0) {
                    throw new IllegalStateException("worker-first-fail");
                }
            }, true);
            BatchExecutor.execute(FrameStage.CURRENT_LOCATION, Collections.singletonList(work), state, true);
            check(work.isDone(0) && work.isDone(1), "main retry finishes both items");
            check(state.skip(BatchPhase.FLEET, items.get(0)), "successful retry item0 gated");
            check(state.skip(BatchPhase.FLEET, items.get(1)), "successful retry item1 gated");
        });
    }

    private static void workerFailureTrips() {
        withQuietDiagnostics(() -> {
            FrameState state = new FrameState();
            List<String> items = Arrays.asList("a", "b", "c");
            BatchWork work = new BatchWork(BatchPhase.ENTITY);
            work.reset(items, index -> { if (index == 1) throw new IllegalStateException("worker-fail"); }, false);
            BatchExecutor.execute(FrameStage.CURRENT_LOCATION, Collections.singletonList(work), state, false);
            check(BatchDiagnostics.isTripped(BatchPhase.ENTITY), "item exception must trip phase");
            check(!work.isDone(1), "failed item not done");
            check(!state.skip(BatchPhase.ENTITY, items.get(1)), "failed item not gated");
            check(work.failure() instanceof IllegalStateException, "worker failure recorded");
        });
    }

    private static void withQuietDiagnostics(final Runnable body) {
        String headless = System.getProperty("java.awt.headless");
        String logs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("galaxy-w4-batch-logs");
            System.setProperty("java.awt.headless", "true");
            System.setProperty("com.fs.starfarer.settings.paths.logs", dir.toString());
            body.run();
        } catch (IOException failure) {
            throw new RuntimeException(failure);
        } finally {
            restore("java.awt.headless", headless);
            restore("com.fs.starfarer.settings.paths.logs", logs);
            if (dir != null) {
                try {
                    Files.deleteIfExists(dir.resolve("aggressive-errors.log"));
                    Files.deleteIfExists(dir);
                } catch (IOException ignored) { }
            }
        }
    }

    private static void restore(final String key, final String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
