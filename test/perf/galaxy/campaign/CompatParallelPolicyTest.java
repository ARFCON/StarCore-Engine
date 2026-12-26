package perf.galaxy.campaign;

import com.fs.starfarer.api.EveryFrameScript;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.api.Verdict;
import perf.galaxy.compat.CompatMode;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.compat.CompatScriptFixtures;
import perf.galaxy.compat.CompatTestSupport;
import perf.galaxy.parallel.PerfRuntime;
import perf.galaxy.test.TestRunner;

/** W6 B7 offline coverage for T5 per-item ParallelPolicy filtering at campaign collection points. */
public final class CompatParallelPolicyTest {
    private static final String ALLOW = "perf.galaxy.compat.CompatScriptFixtures$AllowScript";
    private static final String DENY = "perf.galaxy.compat.CompatScriptFixtures$DenyScript";
    private static final String MAIN = "perf.galaxy.compat.CompatScriptFixtures$MainScript";
    private static final String OTHER = "perf.galaxy.compat.CompatScriptFixtures$OtherScript";

    private CompatParallelPolicyTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T5 per-item parallel policy filters aggressive script batch", CompatParallelPolicyTest::perItemFilters);
        runner.run("compat T5 mainThreadOnly beats allow and default allows", CompatParallelPolicyTest::mainThreadAndDefault);
        runner.run("compat T5 parallel hook only on main thread and workers isolated", CompatParallelPolicyTest::hookMainThread);
        runner.run("compat T5 campaign parallel yield preAdvance does not submit", CompatParallelPolicyTest::yieldNoSubmit);
        runner.run("campaign MainThreadScript marker stays off worker batch", CompatParallelPolicyTest::mainThreadMarker);
    }

    private static void mainThreadMarker() {
        Path mods = CompatTestSupport.newModsDir();
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        try {
            CompatTestSupport.writeEnabled(mods);
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            MainThreadFixture marked = new MainThreadFixture();
            CompatScriptFixtures.AllowScript normal = new CompatScriptFixtures.AllowScript();
            AggressiveScriptBatch.runScripts(List.of(marked, normal), List.of(), false, 1f);
            CompatTestSupport.check(marked.advances == 0, "MainThreadScript script filtered before worker submission");
            CompatTestSupport.check(normal.advances.get() == 1, "normal script still advanced once");
            CompatTestSupport.check(!AggressiveScriptBatch.skipIfPreAdvanced(marked), "marked script remains for vanilla main-thread loop");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(List.of(), List.of(), false, 0f);
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static final class MainThreadFixture implements EveryFrameScript, MainThreadScript {
        int advances;

        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) { advances++; }
    }

    private static void perItemFilters() {
        Path mods = CompatTestSupport.newModsDir();
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        try {
            String extra = "\"parallel\":{\"allowClasses\":[\"" + ALLOW + "\",\"" + DENY + "\",\"" + MAIN
                    + "\"],\"denyClasses\":[\"" + DENY + "\"],\"mainThreadOnly\":[\"" + MAIN + "\"]}";
            CompatTestSupport.writeMod(mods, "par.filter", "par.filter", CompatTestSupport.declaration("par.filter", extra));
            CompatTestSupport.writeEnabled(mods, "par.filter");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            CompatTestSupport.check(AggressiveScriptBatch.enabled(), "script batch enabled for policy test");
            CompatScriptFixtures.AllowScript allow1 = new CompatScriptFixtures.AllowScript();
            CompatScriptFixtures.AllowScript allow2 = new CompatScriptFixtures.AllowScript();
            CompatScriptFixtures.DenyScript deny = new CompatScriptFixtures.DenyScript();
            CompatScriptFixtures.MainScript main = new CompatScriptFixtures.MainScript();
            CompatScriptFixtures.OtherScript other = new CompatScriptFixtures.OtherScript();
            List<Object> scripts = new ArrayList<Object>();
            scripts.add(allow1);
            scripts.add(deny);
            scripts.add(allow2);
            scripts.add(main);
            scripts.add(other);
            AggressiveScriptBatch.runScripts(scripts, List.of(), false, 1f);
            CompatTestSupport.check(allow1.advances.get() == 1 && allow2.advances.get() == 1, "allowed scripts advanced once");
            CompatTestSupport.check(deny.advances.get() == 0, "deny class filtered before worker submission");
            CompatTestSupport.check(main.advances.get() == 0, "mainThreadOnly class filtered before worker submission");
            CompatTestSupport.check(other.advances.get() == 0, "class outside allowClasses filtered before worker submission");
            CompatTestSupport.check(AggressiveScriptBatch.skipIfPreAdvanced(allow1), "allowed script gate published");
            CompatTestSupport.check(!AggressiveScriptBatch.skipIfPreAdvanced(deny), "denied script gate not published");
            CompatTestSupport.check(!CompatRuntime.isParallelAllowed(DENY) && !CompatRuntime.isParallelAllowed(MAIN)
                    && CompatRuntime.isParallelAllowed(ALLOW) && !CompatRuntime.isParallelAllowed(OTHER), "static policy decisions");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(List.of(), List.of(), false, 0f);
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void mainThreadAndDefault() {
        Path mods = CompatTestSupport.newModsDir();
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        try {
            CompatTestSupport.writeEnabled(mods);
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            CompatTestSupport.check(CompatRuntime.isParallelAllowed("x.Any") && CompatRuntime.admitParallel("p", new Object(), "x.Any") == Verdict.DEFAULT,
                    "no rules default allows parallel");
            CompatScriptFixtures.AllowScript one = new CompatScriptFixtures.AllowScript();
            CompatScriptFixtures.OtherScript two = new CompatScriptFixtures.OtherScript();
            AggressiveScriptBatch.runScripts(List.of(one, two), List.of(), false, 1f);
            CompatTestSupport.check(one.advances.get() == 1 && two.advances.get() == 1, "default allows all scripts in batch");
            AggressiveScriptBatch.runScripts(List.of(), List.of(), false, 0f);
            String extra = "\"parallel\":{\"allowClasses\":[\"y.*\"],\"denyClasses\":[\"y.Bad\"],\"mainThreadOnly\":[\"y.Main\"]}";
            CompatTestSupport.writeMod(mods, "par.rules", "par.rules", CompatTestSupport.declaration("par.rules", extra));
            CompatTestSupport.writeEnabled(mods, "par.rules");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTestSupport.check(CompatRuntime.isParallelMainThreadOnly("y.Main") && !CompatRuntime.isParallelDenied("y.Main"), "mainThreadOnly rule recorded");
            CompatTestSupport.check(!CompatRuntime.isParallelAllowed("y.Main"), "mainThreadOnly beats allowClasses");
            CompatTestSupport.check(!CompatRuntime.isParallelAllowed("y.Bad"), "deny beats allowClasses");
            CompatTestSupport.check(CompatRuntime.isParallelAllowed("y.Ok"), "allowed class remains parallel");
            CompatTestSupport.check(CompatRuntime.admitParallel("p", new Object(), "y.Main") == Verdict.DENY, "mainThreadOnly admission denies");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(List.of(), List.of(), false, 0f);
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void hookMainThread() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        String threadsKey = "b7.hook.threads";
        System.clearProperty(threadsKey);
        try {
            CompatTestSupport.writeMod(mods, "par.hook", "par.hook",
                    "{\"schemaVersion\":1,\"id\":\"par.hook\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\"}");
            String body = "public Hook() { }\n"
                    + "private static final Thread MAIN = Thread.currentThread();\n"
                    + "private static synchronized void record(String value) {\n"
                    + "  String key = \"b7.hook.threads\";\n"
                    + "  String old = System.getProperty(key);\n"
                    + "  System.setProperty(key, old == null || old.isEmpty() ? value : old + \",\" + value);\n"
                    + "}\n"
                    + "public String id() { return \"par.hook\"; }\n"
                    + "public String version() { return \"1.0.0\"; }\n"
                    + "public String apiVersion() { return \"1.0\"; }\n"
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) {\n"
                    + "  host.hooks().parallel((phase, item, className) -> {\n"
                    + "    record(Thread.currentThread() == MAIN ? \"main\" : \"worker\");\n"
                    + "    return className.endsWith(\"DenyScript\") ? perf.galaxy.api.Verdict.DENY : perf.galaxy.api.Verdict.ALLOW;\n"
                    + "  });\n"
                    + "}\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("par.hook"), "adapter.jar", List.of("fixture.Hook"),
                    List.of(CompatTestSupport.adapterSource("fixture", "Hook", body)), true);
            CompatTestSupport.writeEnabled(mods, "par.hook");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            List<Object> scripts = new ArrayList<Object>();
            for (int i = 0; i < 40; i++) scripts.add(new CompatScriptFixtures.AllowScript());
            CompatScriptFixtures.DenyScript denied = new CompatScriptFixtures.DenyScript();
            scripts.add(denied);
            AggressiveScriptBatch.runScripts(scripts, List.of(), false, 1f);
            String threads = System.getProperty(threadsKey);
            CompatTestSupport.check(threads != null && threads.contains("main") && !threads.contains("worker"),
                    "adapter parallel hook only invoked on main thread: " + threads);
            CompatTestSupport.check(denied.advances.get() == 0, "hook-denied script filtered");
            int allowed = 0;
            boolean offMain = false;
            for (Object item : scripts) {
                if (item instanceof CompatScriptFixtures.AllowScript) {
                    CompatScriptFixtures.AllowScript script = (CompatScriptFixtures.AllowScript) item;
                    allowed += script.advances.get();
                    if (script.lastAdvanceThread != null && script.lastAdvanceThread != Thread.currentThread()) offMain = true;
                }
            }
            CompatTestSupport.check(allowed == 40, "allowed scripts advanced: " + allowed);
            if (PerfRuntime.workers() > 1) CompatTestSupport.check(offMain, "allowed scripts executed on PerfRuntime workers");
            CompatTestSupport.check(!CompatTestSupport.anyContains(logs, "COMPAT_WORKER_HOOK_IGNORED"), "no worker hook warning");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(List.of(), List.of(), false, 0f);
            System.clearProperty(threadsKey);
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void yieldNoSubmit() {
        Path mods = CompatTestSupport.newModsDir();
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        try {
            CompatTestSupport.writeMod(mods, "par.yield", "par.yield", CompatTestSupport.declaration("par.yield",
                    "\"yields\":[\"campaign.parallel\"]"));
            CompatTestSupport.writeEnabled(mods, "par.yield");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            CompatTestSupport.check(!AggressiveFleetBatch.enabled() && !AggressiveEntityBatch.enabled()
                    && !AggressiveMarketBatch.enabled() && !AggressiveScriptBatch.enabled(), "campaign yield disables aggressive batch enabled gates");
            CompatScriptFixtures.AllowScript script = new CompatScriptFixtures.AllowScript();
            AggressiveScriptBatch.runScripts(List.of(script), List.of(), false, 1f);
            CompatTestSupport.check(script.advances.get() == 0, "yielded preAdvance submits no script work");
            CompatTestSupport.check(!AggressiveScriptBatch.skipIfPreAdvanced(script), "yielded preAdvance publishes no gate");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(List.of(), List.of(), false, 0f);
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void restore(final String key, final String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }
}
