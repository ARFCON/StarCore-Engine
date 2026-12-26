package perf.galaxy.compat;

import java.lang.reflect.Method;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.batch.BatchPhase;
import perf.galaxy.batch.FrameBatch;
import perf.galaxy.batch.FrameStage;
import perf.galaxy.batch.StageOutcome;
import perf.galaxy.campaign.AggressiveMarketBatch;
import perf.galaxy.test.TestRunner;

/** W6 B7 offline coverage for T6 batch policy gate consistency and merge suggestion advisory. */
public final class CompatBatchPolicyTest {
    private CompatBatchPolicyTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T6 deny gate/pending/outcome consistent", CompatBatchPolicyTest::denyGateConsistency);
        runner.run("compat T6 mergeMarketPhases suggestion advisory only", CompatBatchPolicyTest::mergeSuggestionAdvisory);
    }

    private static void denyGateConsistency() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            String extra = "\"batch\":{\"denyStages\":[\"FACTION\"],\"denyPhases\":[\"ENTITY\"]}";
            CompatTestSupport.writeMod(mods, "batch.deny", "batch.deny", CompatTestSupport.declaration("batch.deny", extra));
            CompatTestSupport.writeEnabled(mods, "batch.deny");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            List<String> items = List.of("a", "b", "c");
            AtomicInteger denied = new AtomicInteger();
            FrameBatch.begin();
            FrameBatch.add(FrameStage.FACTION, BatchPhase.ENTITY, items, index -> denied.incrementAndGet());
            CompatTestSupport.check(!FrameBatch.skipPreAdvanced(BatchPhase.MARKET, items.get(0)), "denied stage publishes no gate");
            StageOutcome deniedOutcome = FrameBatch.commit(FrameStage.FACTION);
            CompatTestSupport.check(deniedOutcome.isEmpty() && denied.get() == 0, "denied work not committed or run");
            StageOutcome recorded = FrameBatch.outcome(FrameStage.FACTION);
            CompatTestSupport.check(recorded == null || recorded.isEmpty(), "no outcome published for denied work");
            FrameBatch.add(FrameStage.PEOPLE, BatchPhase.ENTITY, items, index -> denied.incrementAndGet());
            CompatTestSupport.check(FrameBatch.commit(FrameStage.PEOPLE).isEmpty() && denied.get() == 0, "denied phase skipped on allowed stage");
            CompatTestSupport.check(!FrameBatch.skipPreAdvanced(BatchPhase.ENTITY, items.get(0)), "denied phase gate empty");
            AtomicInteger allowed = new AtomicInteger();
            FrameBatch.add(FrameStage.PEOPLE, BatchPhase.FLEET, items, index -> allowed.incrementAndGet());
            StageOutcome allowedOutcome = FrameBatch.commit(FrameStage.PEOPLE);
            CompatTestSupport.check(!allowedOutcome.isEmpty() && allowed.get() == items.size(), "allowed phase executes all items");
            CompatTestSupport.check(FrameBatch.skipPreAdvanced(BatchPhase.FLEET, items.get(0)), "completed item publishes gate");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_BATCH_SKIPPED stage=FACTION phase=ENTITY reason=BATCH_POLICY_DENY"), "denied stage log");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_BATCH_SKIPPED stage=PEOPLE phase=ENTITY reason=BATCH_POLICY_DENY"), "denied phase log");
            FrameBatch.begin();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            FrameBatch.begin();
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void mergeSuggestionAdvisory() {
        Path mods = CompatTestSupport.newModsDir();
        String old = System.getProperty("starsector.galaxy.mergeMarketPhases");
        try {
            String extra = "\"batch\":{\"mergeMarketPhases\":true}";
            CompatTestSupport.writeMod(mods, "batch.merge", "batch.merge", CompatTestSupport.declaration("batch.merge", extra));
            CompatTestSupport.writeEnabled(mods, "batch.merge");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTestSupport.check(CompatRuntime.mergeMarketSuggestion(), "suggestion recorded in snapshot");
            System.clearProperty("starsector.galaxy.mergeMarketPhases");
            Method method = AggressiveMarketBatch.class.getDeclaredMethod("mergePhases");
            method.setAccessible(true);
            Object hostDefault = method.invoke(null);
            CompatTestSupport.check(Boolean.TRUE.equals(hostDefault), "host default follows config (merge on): " + hostDefault);
            System.setProperty("starsector.galaxy.mergeMarketPhases", "false");
            Object hostOptOut = method.invoke(null);
            CompatTestSupport.check(Boolean.FALSE.equals(hostOptOut), "suggestion must not override host opt-out: " + hostOptOut);
            System.setProperty("starsector.galaxy.mergeMarketPhases", "true");
            Object hostOptIn = method.invoke(null);
            CompatTestSupport.check(Boolean.TRUE.equals(hostOptIn), "host property remains the decision point");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            if (old == null) System.clearProperty("starsector.galaxy.mergeMarketPhases");
            else System.setProperty("starsector.galaxy.mergeMarketPhases", old);
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }
}
