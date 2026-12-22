package perf.galaxy.compat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import perf.galaxy.api.CompatReport;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.Verdict;
import perf.galaxy.test.TestRunner;

/** T3 fault isolation/circuit breaker coverage plus snapshot immutability. */
public final class CompatFaultTest {
    private CompatFaultTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T3 policy fault fallback before threshold", CompatFaultTest::policyFaultFallback);
        runner.run("compat T3 three policy faults disable adapter", CompatFaultTest::threePolicyFaultsDisable);
        runner.run("compat T3 constructor faults reach threshold", CompatFaultTest::constructorFaults);
        runner.run("compat T3 hook faults disable and snapshot immutable", CompatFaultTest::hookFaultsDisable);
        runner.run("compat T3 worker thread never calls adapter hook", CompatFaultTest::workerThreadHook);
        runner.run("compat T3 onRegister fault isolated", CompatFaultTest::onRegisterFault);
    }

    private static String jsonWithAdapter(String id) {
        return "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\","
                + "\"adapterJar\":\"lib/a.jar\",\"yields\":[\"render.frame-probe\"]}";
    }

    private static String simpleHeader(String id) {
        return "public String id() { return \"" + id + "\"; }\n"
                + "public String version() { return \"1.0.0\"; }\n"
                + "public String apiVersion() { return \"1.0\"; }\n";
    }

    private static void policyFaultFallback() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.one", "mod.one", jsonWithAdapter("mod.one"));
            String body = simpleHeader("mod.one")
                    + "public perf.galaxy.api.ParallelPolicy parallelPolicy() { throw new RuntimeException(\"parallel boom\"); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.one"), "lib/a.jar", List.of("fixture.ParallelFault"),
                    List.of(CompatTestSupport.adapterSource("fixture", "ParallelFault", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.one");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.active().contains("mod.one"), "adapter with one fault still active");
            CompatTestSupport.check(report.disabled().isEmpty(), "one fault must not disable");
            CompatTestSupport.check(anyLog(logs, "COMPAT_ADAPTER_ERROR id=mod.one method=parallelPolicy count=1"), "fault count=1 logged");
            CompatTestSupport.check(anyLog(logs, "error=RuntimeException:parallel boom"), "fault detail logged");
            CompatTestSupport.check(CompatRuntime.isParallelMainThreadOnly("any.Class"), "fallback marks all mainThreadOnly");
            CompatTestSupport.check(!CompatRuntime.isParallelAllowed("any.Class"), "fallback refuses parallel admission");
            CompatTestSupport.check(CompatRuntime.listenerPolicy() == perf.galaxy.api.ListenerPolicy.DENY_UNKNOWN, "fallback listener DENY_UNKNOWN");
            CompatTestSupport.check(CompatRuntime.maxLanes() == 1, "fallback maxLanes=1");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void threePolicyFaultsDisable() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.three", "mod.three", jsonWithAdapter("mod.three"));
            String body = simpleHeader("mod.three")
                    + "public java.util.List<String> yields() { return java.util.List.of(\"campaign.parallel\"); }\n"
                    + "public perf.galaxy.api.ParallelPolicy parallelPolicy() { throw new RuntimeException(\"p\"); }\n"
                    + "public perf.galaxy.api.BatchPolicy batchPolicy() { throw new RuntimeException(\"b\"); }\n"
                    + "public perf.galaxy.api.RenderPolicy renderPolicy() { throw new RuntimeException(\"r\"); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.three"), "lib/a.jar", List.of("fixture.ThreeFaults"),
                    List.of(CompatTestSupport.adapterSource("fixture", "ThreeFaults", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.three");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.failed().contains("mod.three:ADAPTER_DISABLED_AFTER_ERRORS:renderPolicy"), "disabled failed reason mentions last method");
            CompatTestSupport.check(report.disabled().contains("mod.three:ADAPTER_DISABLED_AFTER_ERRORS"), "disabled report entry");
            CompatTestSupport.check(report.active().contains("mod.three"), "JSON declaration contribution stays active");
            CompatTestSupport.check(anyLog(logs, "method=parallelPolicy count=1") && anyLog(logs, "method=batchPolicy count=2") && anyLog(logs, "method=renderPolicy count=3"), "three faults logged");
            CompatTestSupport.check(anyLog(logs, "ADAPTER_DISABLED_AFTER_ERRORS id=mod.three"), "disable threshold logged");
            CompatTestSupport.check(CompatRuntime.isYielded("render.frame-probe"), "JSON yield applies");
            CompatTestSupport.check(!CompatRuntime.isYielded("campaign.parallel"), "disabled adapter yield removed");
            CompatTestSupport.check(!CompatRuntime.isParallelMainThreadOnly("any.Class"), "disabled adapter fallback removed");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void constructorFaults() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.boom", "mod.boom", jsonWithAdapter("mod.boom"));
            List<String> names = List.of("fixture.Boom1", "fixture.Boom2", "fixture.Boom3");
            List<String> sources = new ArrayList<String>();
            for (int i = 1; i <= 3; i++) {
                String body = "static { if (System.nanoTime() > 0L) throw new AssertionError(\"boom" + i + "\"); }\n"
                        + simpleHeader("mod.boom");
                sources.add(CompatTestSupport.adapterSource("fixture", "Boom" + i, body));
            }
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.boom"), "lib/a.jar", names, sources, true);
            CompatTestSupport.writeEnabled(mods, "mod.boom");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(anyLog(logs, "method=construct count=3"), "three constructor faults");
            CompatTestSupport.check(report.failed().contains("mod.boom:ADAPTER_DISABLED_AFTER_ERRORS:load failed"), "load disabled reason");
            CompatTestSupport.check(report.active().contains("mod.boom") && CompatRuntime.isYielded("render.frame-probe"), "JSON contribution survives");
            CompatTestSupport.check(CompatTestSupport.anyContains(report.disabled(), "mod.boom:ADAPTER_DISABLED_AFTER_ERRORS"), "disabled entry recorded");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void hookFaultsDisable() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.hook", "mod.hook", jsonWithAdapter("mod.hook"));
            String body = simpleHeader("mod.hook")
                    + "public java.util.List<String> yields() { return java.util.List.of(\"campaign.parallel\"); }\n"
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { host.hooks().render(className -> { throw new IllegalStateException(\"hook boom\"); }); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.hook"), "lib/a.jar", List.of("fixture.HookFault"),
                    List.of(CompatTestSupport.adapterSource("fixture", "HookFault", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.hook");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatSnapshot before = CompatRuntime.snapshot();
            CompatTestSupport.check(before.isYielded("campaign.parallel"), "adapter yield present before faults");
            CompatTestSupport.check(before.disabledOwners.isEmpty(), "before snapshot has no disabled owner");
            CompatTestSupport.check(CompatRuntime.allowRenderCommand("a.One") == Verdict.DENY, "hook throw is conservative deny");
            CompatTestSupport.check(CompatRuntime.allowRenderCommand("b.Two") == Verdict.DENY, "second hook fault deny");
            CompatTestSupport.check(anyLog(logs, "method=renderHook count=1") && anyLog(logs, "method=renderHook count=2"), "two faults logged");
            CompatTestSupport.check(CompatRuntime.allowRenderCommand("c.Three") == Verdict.DENY, "third hook fault deny");
            CompatTestSupport.check(anyLog(logs, "ADAPTER_DISABLED_AFTER_ERRORS id=mod.hook count=3"), "third fault disables");
            CompatSnapshot after = CompatRuntime.snapshot();
            CompatTestSupport.check(before != after, "disable publishes a new snapshot");
            CompatTestSupport.check(before.isYielded("campaign.parallel") && before.disabledOwners.isEmpty(), "old snapshot unchanged");
            CompatTestSupport.check(!after.isYielded("campaign.parallel"), "new snapshot removes adapter yield");
            CompatTestSupport.check(after.isYielded("render.frame-probe"), "JSON yield remains in new snapshot");
            CompatTestSupport.check(after.disabledOwners.contains("mod.hook"), "new snapshot records disabled owner");
            CompatTestSupport.check(CompatRuntime.allowRenderCommand("d.Four") == Verdict.DEFAULT, "disabled hook no longer called");
            CompatTestSupport.check(!anyLog(logs, "method=renderHook count=4"), "no fourth hook fault");
            CompatReport report = CompatRuntime.currentReport();
            CompatTestSupport.check(report.disabled().contains("mod.hook:ADAPTER_DISABLED_AFTER_ERRORS"), "report reflects runtime disable");
            CompatTestSupport.check(report.active().contains("mod.hook"), "JSON-only active after adapter disable");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void workerThreadHook() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.worker", "mod.worker",
                    "{\"schemaVersion\":1,\"id\":\"mod.worker\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\","
                    + "\"adapterJar\":\"lib/a.jar\",\"parallel\":{\"denyClasses\":[\"static.Deny\"]}}");
            String body = "static final java.util.concurrent.atomic.AtomicInteger CALLS = new java.util.concurrent.atomic.AtomicInteger();\n"
                    + simpleHeader("mod.worker")
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { host.hooks().parallel((phase, item, className) -> { CALLS.incrementAndGet(); return perf.galaxy.api.Verdict.DENY; }); }\n"
                    + "public int calls() { return CALLS.get(); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.worker"), "lib/a.jar", List.of("fixture.WorkerHook"),
                    List.of(CompatTestSupport.adapterSource("fixture", "WorkerHook", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.worker");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            final Verdict[] results = new Verdict[2];
            Thread worker = new Thread(() -> {
                results[0] = CompatRuntime.admitParallel("phase", new Object(), "static.Deny");
                results[1] = CompatRuntime.admitParallel("phase", new Object(), "x.Item");
            }, "compat-test-worker");
            worker.start();
            try {
                worker.join();
            } catch (InterruptedException interrupted) {
                Thread.currentThread().interrupt();
                throw new AssertionError("worker join interrupted");
            }
            CompatTestSupport.check(results[0] == Verdict.DENY, "static deny still applies on worker thread");
            CompatTestSupport.check(results[1] == Verdict.DEFAULT, "hook ignored on worker thread");
            CompatTestSupport.check(anyLog(logs, "COMPAT_WORKER_HOOK_IGNORED hook=parallel"), "worker hook ignore logged");
            CompatTestSupport.check(anyLog(logs, "method=parallelHook") == false, "no adapter fault on worker");
            // Prove the hook is otherwise called on the captured main thread.
            CompatTestSupport.check(CompatRuntime.admitParallel("phase", new Object(), "x.Item") == Verdict.DENY, "main thread hook executes and denies");
            CompatTestSupport.check(!anyLog(logs, "method=parallelHook"), "hook DENY did not fault");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_ADAPTER id=mod.worker") == false, "no adapter logs unexpectedly");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void onRegisterFault() {
        Path mods = CompatTestSupport.newModsDir();
        List<String> logs = new ArrayList<String>();
        try {
            CompatTestSupport.writeMod(mods, "mod.reg", "mod.reg", jsonWithAdapter("mod.reg"));
            String body = simpleHeader("mod.reg")
                    + "public java.util.List<String> yields() { return java.util.List.of(\"campaign.parallel\"); }\n"
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { throw new IllegalStateException(\"register boom\"); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("mod.reg"), "lib/a.jar", List.of("fixture.RegisterFault"),
                    List.of(CompatTestSupport.adapterSource("fixture", "RegisterFault", body)), true);
            CompatTestSupport.writeEnabled(mods, "mod.reg");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            CompatTestSupport.check(anyLog(logs, "method=onRegister count=1"), "onRegister fault counted");
            CompatTestSupport.check(CompatRuntime.isYielded("campaign.parallel"), "one onRegister fault keeps adapter contribution");
            CompatTestSupport.check(CompatRuntime.isYielded("render.frame-probe"), "JSON yield still applies");
            CompatTestSupport.check(CompatRuntime.currentReport().active().contains("mod.reg"), "mod active after one fault");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static boolean anyLog(List<String> logs, String needle) {
        return CompatTestSupport.anyContains(logs, needle);
    }
}
