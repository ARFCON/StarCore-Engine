package io.combatturbo.agent.ai;

import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.compat.CompatMode;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.compat.CompatTestSupport;
import perf.galaxy.parallel.PerfRuntime;
import perf.galaxy.test.TestRunner;

/** W6 B7 offline coverage for T5 CT DualLaneGate/ParallelAiRuntime per-item policy. */
public final class CtParallelCompatTest {
    private CtParallelCompatTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T5 CT DualLaneGate and ParallelAiRuntime collection filter", CtParallelCompatTest::ctCollectionFilter);
    }

    public static final class OkItem {
    }

    public static final class DenyItem {
    }

    public static final class MainItem {
    }

    public static final class OtherItem {
    }

    private static void ctCollectionFilter() {
        Path mods = CompatTestSupport.newModsDir();
        String ok = OkItem.class.getName();
        String deny = DenyItem.class.getName();
        String main = MainItem.class.getName();
        try {
            String extra = "\"parallel\":{\"allowClasses\":[\"" + ok + "\",\"" + deny + "\",\"" + main
                    + "\"],\"denyClasses\":[\"" + deny + "\"],\"mainThreadOnly\":[\"" + main + "\"]}";
            CompatTestSupport.writeMod(mods, "ct.par", "ct.par", CompatTestSupport.declaration("ct.par", extra));
            CompatTestSupport.writeEnabled(mods, "ct.par");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            OkItem okItem = new OkItem();
            CompatTestSupport.check(ParallelAiRuntime.compatAllows(okItem, okItem), "allowed actor/AI pass CT collection filter");
            CompatTestSupport.check(!ParallelAiRuntime.compatAllows(new DenyItem(), okItem), "denied actor rejected at CT collection point");
            CompatTestSupport.check(!ParallelAiRuntime.compatAllows(okItem, new MainItem()), "mainThreadOnly AI rejected at CT collection point");
            CompatTestSupport.check(!ParallelAiRuntime.compatAllows(okItem, new OtherItem()), "class outside allow list rejected at CT collection point");
            CompatTestSupport.check(DualLaneGate.compatAdmits(okItem, okItem), "DualLaneGate gate allows admitted class");
            CompatTestSupport.check(!DualLaneGate.compatAdmits(okItem, new MainItem()), "DualLaneGate gate rejects mainThreadOnly class");
            CompatTestSupport.check(CombatWorkerPool.admitItem(okItem) && !CombatWorkerPool.admitItem(new DenyItem()), "CombatWorkerPool per-item helper uses frozen policy");
            CompatTestSupport.check(CombatWorkerPool.parallelEnabled(), "combat.ai.parallel enabled by default");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTestSupport.writeMod(mods, "ct.yield", "ct.yield", CompatTestSupport.declaration("ct.yield",
                    "\"yields\":[\"combat.ai.parallel\"]"));
            CompatTestSupport.writeEnabled(mods, "ct.par", "ct.yield");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTestSupport.check(!CombatWorkerPool.parallelEnabled(), "combat.ai.parallel yield disables CT lane switch");
            CompatTestSupport.check(!ParallelAiRuntime.compatAllows(okItem, okItem), "combat.ai.parallel yield rejects CT collection");
            AtomicInteger calls = new AtomicInteger();
            AtomicInteger workerCalls = new AtomicInteger();
            CombatWorkerPool pool = new CombatWorkerPool(2);
            try {
                boolean okRun = pool.run(8, index -> {
                    calls.incrementAndGet();
                    if (PerfRuntime.isWorkerThread()) workerCalls.incrementAndGet();
                });
                CompatTestSupport.check(okRun && calls.get() == 8 && workerCalls.get() == 0, "yielded CombatWorkerPool runs serial on main");
            } finally {
                pool.close();
            }
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }
}
