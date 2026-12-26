package perf.galaxy.campaign;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.api.campaign.BuffManagerAPI;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.input.InputEventAPI;
import com.fs.starfarer.api.ui.UIPanelAPI;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.ParallelGuardTransformer;
import perf.galaxy.agent.FleetMembershipVersionPatcher;
import perf.galaxy.batch.BatchDiagnostics;
import perf.galaxy.batch.BatchPhase;
import perf.galaxy.batch.ParallelLocks;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.test.TestRunner;

/** R10 concurrency hardening: partition locks, session diagnostics, and shared-state guards. */
public final class ParallelSafetyTest {
    private ParallelSafetyTest() { }

    public static void register(final TestRunner runner) {
        runner.run("parallel locks: same owner serializes", ParallelSafetyTest::sameOwnerSerializes);
        runner.run("parallel locks: distinct owners run concurrently", ParallelSafetyTest::distinctOwners);
        runner.run("parallel locks: FLEET/ENTITY/MARKET jobs share location partition", ParallelSafetyTest::threePhaseSameLocation);
        runner.run("batch diagnostics: beginRun archives old log and writes RUN header", ParallelSafetyTest::sessionArchive);
        runner.run("batch diagnostics: trip logs once per phase per session", ParallelSafetyTest::tripOnce);
        runner.run("script batch: GL/UI script stays on main while safe script runs parallel", ParallelSafetyTest::glScriptStaysMain);
        runner.run("script batch: script-list mutator stays on main while safe script runs parallel", ParallelSafetyTest::scriptListMutatorStaysMain);
        runner.run("script batch: UI/input API and same-origin helper UI scripts stay on main", ParallelSafetyTest::uiApiAndHelperStaysMain);
        runner.run("script batch: per-script failure quarantines without session fallback", ParallelSafetyTest::scriptFailureIsolation);
        runner.run("parallel guard: locks shared state and null-guards comparator", ParallelSafetyTest::guardPatches);
        runner.run("parallel guard: patched BuffManager serializes concurrent advance", ParallelSafetyTest::buffManagerGuard);
    }

    private static void sameOwnerSerializes() {
        final Object owner = new Object();
        final AtomicInteger active = new AtomicInteger();
        final AtomicInteger max = new AtomicInteger();
        final AtomicInteger runs = new AtomicInteger();
        final int threads = 8;
        final int iterations = 16;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<Future<?>>();
        for (int t = 0; t < threads; t++) {
            futures.add(pool.submit(() -> {
                await(start);
                for (int i = 0; i < iterations; i++) {
                    ParallelLocks.run(owner, () -> {
                        int current = active.incrementAndGet();
                        max.accumulateAndGet(current, Math::max);
                        runs.incrementAndGet();
                        sleepQuietly(1L);
                        active.decrementAndGet();
                    });
                }
            }));
        }
        start.countDown();
        awaitFutures(futures);
        pool.shutdownNow();
        check(max.get() == 1, "same owner must serialize; max concurrency=" + max.get());
        check(runs.get() == threads * iterations, "all locked runs completed: " + runs.get());
    }

    private static void distinctOwners() {
        final CountDownLatch inside = new CountDownLatch(2);
        final CountDownLatch release = new CountDownLatch(1);
        ExecutorService pool = Executors.newFixedThreadPool(2);
        Future<?> first = pool.submit(() -> ParallelLocks.run(new Object(), () -> {
            inside.countDown(); await(release);
        }));
        Future<?> second = pool.submit(() -> ParallelLocks.run(new Object(), () -> {
            inside.countDown(); await(release);
        }));
        boolean bothInside = awaitQuietly(inside, 3_000L);
        release.countDown();
        awaitFuture(first); awaitFuture(second);
        pool.shutdownNow();
        check(bothInside, "distinct owners must run concurrently");
        final Object reentrant = new Object();
        ParallelLocks.run(reentrant, () -> ParallelLocks.run(reentrant, () -> { }));
    }

    private static void threePhaseSameLocation() {
        final Object location = new Object();
        final AtomicInteger active = new AtomicInteger();
        final AtomicInteger max = new AtomicInteger();
        final AtomicInteger runs = new AtomicInteger();
        String[] phases = { "FLEET", "ENTITY", "MARKET" };
        ExecutorService pool = Executors.newFixedThreadPool(phases.length);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<?>> futures = new ArrayList<Future<?>>();
        for (String phase : phases) {
            futures.add(pool.submit(() -> {
                await(start);
                for (int i = 0; i < 20; i++) {
                    ParallelLocks.run(location, () -> {
                        int current = active.incrementAndGet();
                        max.accumulateAndGet(current, Math::max);
                        runs.incrementAndGet();
                        sleepQuietly(1L);
                        active.decrementAndGet();
                    });
                }
            }));
        }
        start.countDown();
        awaitFutures(futures);
        pool.shutdownNow();
        check(runs.get() == 60, "all three phases ran 20 times: " + runs.get());
        check(max.get() == 1, "same-location FLEET/ENTITY/MARKET jobs must serialize; max=" + max.get());
    }

    private static void sessionArchive() {
        Path dir = null; String oldLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        String oldHeadless = System.getProperty("java.awt.headless");
        try {
            dir = Files.createTempDirectory("gk-r10-diag-");
            System.setProperty("java.awt.headless", "true");
            System.setProperty("com.fs.starfarer.settings.paths.logs", dir.toString());
            BatchDiagnostics.resetForTests();
            Files.writeString(dir.resolve("aggressive-errors.log"), "OLD-CURRENT FALLBACK\n", StandardCharsets.UTF_8);
            Files.writeString(dir.resolve("aggressive-errors.history.log"), "OLD-HISTORY\n", StandardCharsets.UTF_8);
            BatchDiagnostics.beginRun();
            String current = Files.readString(dir.resolve("aggressive-errors.log"), StandardCharsets.UTF_8);
            String history = Files.readString(dir.resolve("aggressive-errors.history.log"), StandardCharsets.UTF_8);
            String[] lines = current.split("\\R");
            check(history.contains("OLD-HISTORY") && history.contains("OLD-CURRENT"), "history keeps old history and previous run");
            check(lines.length > 0 && lines[0].matches("# RUN \\S+ \\d+"), "first line must be '# RUN <runId> <epochMillis>': " + lines[0]);
            check(!current.contains("OLD-CURRENT"), "fresh run log must not contain old fallback lines");
            check(BatchDiagnostics.logFile().equals(dir.resolve("aggressive-errors.log")), "logFile honors logs dir");
            check(BatchDiagnostics.historyFile().equals(dir.resolve("aggressive-errors.history.log")), "historyFile honors logs dir");
            BatchDiagnostics.beginRun();
            check(Files.readString(dir.resolve("aggressive-errors.log"), StandardCharsets.UTF_8).equals(current),
                    "beginRun is idempotent for the same logs dir");
        } catch (IOException failure) {
            throw new AssertionError(failure);
        } finally {
            restore("com.fs.starfarer.settings.paths.logs", oldLogs);
            restore("java.awt.headless", oldHeadless);
            deleteTree(dir);
            BatchDiagnostics.resetForTests();
        }
    }

    private static void tripOnce() {
        Path dir = null; String oldLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        String oldHeadless = System.getProperty("java.awt.headless");
        try {
            dir = Files.createTempDirectory("gk-r10-trip-");
            System.setProperty("java.awt.headless", "true");
            System.setProperty("com.fs.starfarer.settings.paths.logs", dir.toString());
            BatchDiagnostics.resetForTests();
            BatchDiagnostics.beginRun();
            BatchDiagnostics.trip("worker-frame-test", BatchPhase.FLEET, new IllegalStateException("boom"));
            check(BatchDiagnostics.isTripped(BatchPhase.FLEET), "phase tripped");
            BatchDiagnostics.trip("worker-frame-test", BatchPhase.FLEET, new IllegalStateException("boom-2"));
            BatchDiagnostics.trip("worker-frame-test", BatchPhase.ENTITY, new IllegalStateException("entity-boom"));
            check(BatchDiagnostics.isTripped(BatchPhase.ENTITY), "second phase tripped independently");
            List<String> lines = Files.readAllLines(dir.resolve("aggressive-errors.log"), StandardCharsets.UTF_8);
            int fallback = 0;
            for (String line : lines) if (line.contains("FALLBACK")) fallback++;
            check(fallback == 2, "one FALLBACK per tripped phase, got " + fallback);
            check(fallbackLineCount(lines, "phase=FLEET") == 1, "FLEET fallback logged once");
            BatchDiagnostics.resetForTests();
            check(!BatchDiagnostics.isTripped(BatchPhase.FLEET), "test reset clears session trip");
        } catch (IOException failure) {
            throw new AssertionError(failure);
        } finally {
            restore("com.fs.starfarer.settings.paths.logs", oldLogs);
            restore("java.awt.headless", oldHeadless);
            deleteTree(dir);
            BatchDiagnostics.resetForTests();
        }
    }

    private static void glScriptStaysMain() {
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        String oldLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        String oldHeadless = System.getProperty("java.awt.headless");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("gk-r10-script-gl-");
            System.setProperty("java.awt.headless", "true");
            System.setProperty("com.fs.starfarer.settings.paths.logs", dir.toString());
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            BatchDiagnostics.resetForTests();
            CompatRuntime.resetForTests();
            ScriptThreadPolicy.resetForTests();
            BatchDiagnostics.beginRun();
            check(AggressiveScriptBatch.enabled(), "script batch enabled before GL test");
            GlScript gl = new GlScript();
            CountingScript safe = new CountingScript();
            check(ScriptThreadPolicy.requiresMainThread(gl), "GL-referencing script must be main-thread only");
            check(!ScriptThreadPolicy.requiresMainThread(safe), "plain script must stay parallel-eligible");
            AggressiveScriptBatch.runScripts(Arrays.asList(gl, safe), Collections.emptyList(), false, 1f);
            check(gl.advances.get() == 0, "GL script must not be submitted to workers");
            check(safe.advances.get() == 1, "safe script advanced once in parallel batch");
            check(!AggressiveScriptBatch.skipIfPreAdvanced(gl), "GL script must stay for vanilla main loop");
            check(AggressiveScriptBatch.skipIfPreAdvanced(safe), "safe script must be gated after parallel advance");
            check(!BatchDiagnostics.isTripped(BatchPhase.SCRIPT), "classification must not trip SCRIPT fallback");
            check(!Files.readString(dir.resolve("aggressive-errors.log"), StandardCharsets.UTF_8)
                    .contains("FALLBACK"), "classification must not log FALLBACK");
        } catch (IOException failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(Collections.emptyList(), Collections.emptyList(), false, 0f);
            ScriptThreadPolicy.resetForTests();
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            restore("com.fs.starfarer.settings.paths.logs", oldLogs);
            restore("java.awt.headless", oldHeadless);
            deleteTree(dir);
            BatchDiagnostics.resetForTests();
            CompatRuntime.resetForTests();
        }
    }

    private static void scriptListMutatorStaysMain() {
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        String oldLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        String oldHeadless = System.getProperty("java.awt.headless");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("gk-r10-script-mutator-");
            System.setProperty("java.awt.headless", "true");
            System.setProperty("com.fs.starfarer.settings.paths.logs", dir.toString());
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            BatchDiagnostics.resetForTests();
            CompatRuntime.resetForTests();
            ScriptThreadPolicy.resetForTests();
            BatchDiagnostics.beginRun();
            check(AggressiveScriptBatch.enabled(), "script batch enabled before mutator test");
            ScriptListMutator mutator = new ScriptListMutator();
            ScriptListMutatorChild inherited = new ScriptListMutatorChild();
            CountingScript safe = new CountingScript();
            check(ScriptThreadPolicy.requiresMainThread(mutator), "script-list mutator must be main-thread only");
            check(ScriptThreadPolicy.requiresMainThread(inherited), "mutating-superclass child must be main-thread only");
            check(!ScriptThreadPolicy.requiresMainThread(safe), "plain script must stay parallel-eligible");
            AggressiveScriptBatch.runScripts(Arrays.asList(mutator, inherited, safe), Collections.emptyList(), false, 1f);
            check(mutator.advances.get() == 0, "script-list mutator must not be submitted to workers");
            check(inherited.advances.get() == 0, "inherited mutator must not be submitted to workers");
            check(safe.advances.get() == 1, "safe script advanced once in parallel batch");
            check(!AggressiveScriptBatch.skipIfPreAdvanced(mutator), "mutator must stay for vanilla main loop");
            check(!AggressiveScriptBatch.skipIfPreAdvanced(inherited), "inherited mutator must stay for vanilla main loop");
            check(AggressiveScriptBatch.skipIfPreAdvanced(safe), "safe script is gated after parallel advance");
            check(!BatchDiagnostics.isTripped(BatchPhase.SCRIPT), "preclassification must not trip SCRIPT fallback");
            check(!Files.readString(dir.resolve("aggressive-errors.log"), StandardCharsets.UTF_8)
                    .contains("FALLBACK"), "preclassification must not log FALLBACK");
        } catch (IOException failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(Collections.emptyList(), Collections.emptyList(), false, 0f);
            ScriptThreadPolicy.resetForTests();
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            restore("com.fs.starfarer.settings.paths.logs", oldLogs);
            restore("java.awt.headless", oldHeadless);
            deleteTree(dir);
            BatchDiagnostics.resetForTests();
            CompatRuntime.resetForTests();
        }
    }

    private static void scriptFailureIsolation() {
        String oldFrame = System.getProperty("starsector.galaxy.frameBatch");
        String oldAgg = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        String oldScript = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        String oldLogs = System.getProperty("com.fs.starfarer.settings.paths.logs");
        String oldHeadless = System.getProperty("java.awt.headless");
        Path dir = null;
        try {
            dir = Files.createTempDirectory("gk-r10-script-iso-");
            System.setProperty("java.awt.headless", "true");
            System.setProperty("com.fs.starfarer.settings.paths.logs", dir.toString());
            System.setProperty("starsector.galaxy.frameBatch", "true");
            System.setProperty("starsector.galaxy.aggressiveCampaignParallel", "true");
            System.setProperty("starsector.galaxy.aggressiveScriptParallel", "true");
            BatchDiagnostics.resetForTests();
            CompatRuntime.resetForTests();
            ScriptThreadPolicy.resetForTests();
            BatchDiagnostics.beginRun();
            check(AggressiveScriptBatch.enabled(), "script batch should be enabled before failure");
            FailingScript failing = new FailingScript();
            AggressiveScriptBatch.runScripts(Collections.singletonList(failing), Collections.emptyList(), false, 1f);
            check(failing.attempts.get() == 1, "failing script attempted once");
            check(!BatchDiagnostics.isTripped(BatchPhase.SCRIPT), "single script failure must not trip SCRIPT");
            check(AggressiveScriptBatch.enabled(), "script batch must remain enabled after script failure");
            check(ScriptThreadPolicy.requiresMainThread(failing.getClass()), "failed class isolated to main");
            check(!AggressiveScriptBatch.skipIfPreAdvanced(failing), "failed script left for vanilla main loop");
            String log = Files.readString(dir.resolve("aggressive-errors.log"), StandardCharsets.UTF_8);
            check(!log.contains("FALLBACK"), "per-script isolation must not log session FALLBACK");
            check(log.contains("aggressive-script-isolated"), "isolated script failure recorded");
            check(log.contains("script-fail"), "isolated failure detail recorded");
            CountingScript after = new CountingScript();
            AggressiveScriptBatch.runScripts(Arrays.asList(failing, after), Collections.emptyList(), false, 1f);
            check(failing.attempts.get() == 1, "quarantined script must not be resubmitted to workers");
            check(after.advances.get() == 1, "other scripts must still advance after failure");
            check(!AggressiveScriptBatch.skipIfPreAdvanced(failing), "quarantined script stays with main loop");
            check(AggressiveScriptBatch.skipIfPreAdvanced(after), "healthy script still gated after parallel advance");
            ScriptThreadPolicy.resetForTests();
            FailingScript mixedFailing = new FailingScript();
            CountingScript peer = new CountingScript();
            AggressiveScriptBatch.runScripts(Arrays.asList(mixedFailing, peer), Collections.emptyList(), false, 1f);
            check(mixedFailing.attempts.get() == 1, "failing script attempted once in mixed batch");
            check(!BatchDiagnostics.isTripped(BatchPhase.SCRIPT), "mixed-batch failure must not trip SCRIPT");
            if (peer.advances.get() == 0) {
                check(!AggressiveScriptBatch.skipIfPreAdvanced(peer),
                        "peer that did not run must stay ungated for vanilla main loop");
            } else {
                check(peer.advances.get() == 1, "peer runs at most once in mixed batch");
                check(AggressiveScriptBatch.skipIfPreAdvanced(peer),
                        "peer that ran must be gated against double advance");
            }
        } catch (IOException failure) {
            throw new AssertionError(failure);
        } finally {
            AggressiveScriptBatch.runScripts(Collections.emptyList(), Collections.emptyList(), false, 0f);
            ScriptThreadPolicy.resetForTests();
            restore("starsector.galaxy.frameBatch", oldFrame);
            restore("starsector.galaxy.aggressiveCampaignParallel", oldAgg);
            restore("starsector.galaxy.aggressiveScriptParallel", oldScript);
            restore("com.fs.starfarer.settings.paths.logs", oldLogs);
            restore("java.awt.headless", oldHeadless);
            deleteTree(dir);
            BatchDiagnostics.resetForTests();
            CompatRuntime.resetForTests();
        }
    }

    private static void guardPatches() {
        try {
            byte[] fleetDir = ParallelGuardTransformer.patchFleetData(readClass("com/fs/starfarer/campaign/fleet/FleetData.class"));
            byte[] buffDir = ParallelGuardTransformer.patchBuffManager(readClass("com/fs/starfarer/campaign/BuffManager.class"));
            byte[] routeDir = ParallelGuardTransformer.patchRouteManager(readClass("com/fs/starfarer/api/impl/campaign/fleets/RouteManager.class"));
            byte[] compDir = ParallelGuardTransformer.patchFleetDataComparator(readClass("com/fs/starfarer/campaign/fleet/FleetData$1.class"));
            check(fleetDir != null && buffDir != null && routeDir != null && compDir != null, "all guard targets patched");
            check(synchronizedMethod(fleetDir, "syncMemberLists"), "FleetData syncMemberLists synchronized");
            check(synchronizedMethod(buffDir, "advance"), "BuffManager advance synchronized");
            check(synchronizedMethod(routeDir, "addRoute"), "RouteManager addRoute synchronized");
            check(comparatorNullGuard(compDir), "FleetData$1 comparator null guard present");
            check(ParallelGuardTransformer.patchFleetData(fleetDir) == null, "FleetData guard patch idempotent");
            check(ParallelGuardTransformer.patchFleetDataComparator(compDir) == null, "comparator guard patch idempotent");
            byte[] chained = FleetMembershipVersionPatcher.patch(fleetDir);
            check(chained != null && synchronizedMethod(chained, "syncMemberLists"),
                    "membership version patch preserves guard synchronization");
            GuardLoader loader = new GuardLoader(ParallelSafetyTest.class.getClassLoader());
            loader.define("com.fs.starfarer.campaign.fleet.FleetData", fleetDir);
            loader.define("com.fs.starfarer.campaign.fleet.FleetData$1", compDir);
            loader.define("com.fs.starfarer.campaign.BuffManager", buffDir);
            loader.define("com.fs.starfarer.api.impl.campaign.fleets.RouteManager", routeDir);
            loader.resolve();
            GuardLoader chainLoader = new GuardLoader(ParallelSafetyTest.class.getClassLoader());
            chainLoader.define("com.fs.starfarer.campaign.fleet.FleetData", chained);
            chainLoader.resolve();
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static void buffManagerGuard() {
        try {
            byte[] patchedBytes = ParallelGuardTransformer.patchBuffManager(
                    readClass("com/fs/starfarer/campaign/BuffManager.class"));
            check(patchedBytes != null, "BuffManager patched");
            GuardLoader loader = new GuardLoader(ParallelSafetyTest.class.getClassLoader());
            Class<?> type = loader.define("com.fs.starfarer.campaign.BuffManager", patchedBytes);
            Class<?> memberType = Class.forName("com.fs.starfarer.campaign.fleet.FleetMember", false,
                    ParallelSafetyTest.class.getClassLoader());
            Constructor<?> constructor = type.getConstructor(memberType);
            Object manager = constructor.newInstance(new Object[] { null });
            SlowBuff buff = new SlowBuff();
            Field buffs = type.getDeclaredField("buffs");
            buffs.setAccessible(true);
            List<Object> list = new ArrayList<Object>();
            list.add(buff);
            buffs.set(manager, list);
            Method advance = type.getMethod("advance", float.class);
            ExecutorService pool = Executors.newFixedThreadPool(2);
            CountDownLatch start = new CountDownLatch(1);
            List<Future<?>> futures = new ArrayList<Future<?>>();
            for (int t = 0; t < 2; t++) {
                futures.add(pool.submit(() -> {
                    await(start);
                    for (int i = 0; i < 15; i++) {
                        try { advance.invoke(manager, Float.valueOf(1f)); }
                        catch (ReflectiveOperationException failure) { throw new AssertionError(failure); }
                    }
                }));
            }
            start.countDown();
            awaitFutures(futures);
            pool.shutdownNow();
            check(buff.advances.get() == 30, "buff advanced 30 times: " + buff.advances.get());
            check(buff.max.get() == 1, "patched BuffManager.advance must serialize; max=" + buff.max.get());
        } catch (ReflectiveOperationException failure) {
            throw new AssertionError(failure);
        } catch (IOException failure) {
            throw new AssertionError(failure);
        }
    }

    private static boolean synchronizedMethod(final byte[] bytes, final String name) {
        for (MethodNode method : methods(bytes)) {
            if (name.equals(method.name) && (method.access & Opcodes.ACC_SYNCHRONIZED) != 0) return true;
        }
        return false;
    }

    private static boolean comparatorNullGuard(final byte[] bytes) {
        for (MethodNode method : methods(bytes)) {
            if (!"super".equals(method.name)) continue;
            AbstractInsnNode first = real(method.instructions.getFirst());
            AbstractInsnNode second = first == null ? null : real(first.getNext());
            return first != null && first.getOpcode() == Opcodes.ALOAD
                    && second != null && second.getOpcode() == Opcodes.IFNULL;
        }
        return false;
    }

    private static List<MethodNode> methods(final byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node.methods;
    }

    private static AbstractInsnNode real(AbstractInsnNode node) {
        AbstractInsnNode current = node;
        while (current != null && current.getOpcode() < 0) current = current.getNext();
        return current;
    }

    private static byte[] readClass(final String resource) throws IOException {
        try (InputStream input = ParallelSafetyTest.class.getClassLoader().getResourceAsStream(resource)) {
            check(input != null, "missing game class resource: " + resource);
            return input.readAllBytes();
        }
    }

    private static int fallbackLineCount(final List<String> lines, final String token) {
        int count = 0;
        for (String line : lines) if (line.contains("FALLBACK") && line.contains(token)) count++;
        return count;
    }

    private static void await(final CountDownLatch latch) {
        try { latch.await(); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); throw new AssertionError(failure); }
    }

    private static boolean awaitQuietly(final CountDownLatch latch, final long millis) {
        try { return latch.await(millis, TimeUnit.MILLISECONDS); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); return false; }
    }

    private static void awaitFutures(final List<Future<?>> futures) {
        for (Future<?> future : futures) awaitFuture(future);
    }

    private static void awaitFuture(final Future<?> future) {
        try { future.get(10, TimeUnit.SECONDS); }
        catch (Exception failure) { throw new AssertionError(failure); }
    }

    private static void sleepQuietly(final long millis) {
        try { Thread.sleep(millis); }
        catch (InterruptedException failure) { Thread.currentThread().interrupt(); }
    }

    private static void restore(final String key, final String value) {
        if (value == null) System.clearProperty(key);
        else System.setProperty(key, value);
    }

    private static void deleteTree(final Path dir) {
        if (dir == null) return;
        try (java.util.stream.Stream<Path> stream = Files.walk(dir)) {
            stream.sorted(java.util.Comparator.reverseOrder()).forEach(path -> {
                try { Files.deleteIfExists(path); } catch (IOException ignored) { }
            });
        } catch (IOException ignored) { }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class FailingScript implements EveryFrameScript {
        final AtomicInteger attempts = new AtomicInteger();
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) {
            attempts.incrementAndGet();
            throw new IllegalStateException("script-fail");
        }
    }

    private static final class GlScript implements EveryFrameScript {
        final AtomicInteger advances = new AtomicInteger();
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) {
            if (amount < 0f) org.lwjgl.opengl.GL11.glPushAttrib(0);
            advances.incrementAndGet();
        }
    }

    private static final class CountingScript implements EveryFrameScript {
        final AtomicInteger advances = new AtomicInteger();
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) { advances.incrementAndGet(); }
    }

    /** Mirrors mod scripts (niko_MPC_conditionRemovalScript) that mutate CampaignEngine.scripts. */
    private static class ScriptListMutator implements EveryFrameScript {
        final AtomicInteger advances = new AtomicInteger();
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) {
            if (amount < 0f) mutateList();
            advances.incrementAndGet();
        }
        private void mutateList() {
            com.fs.starfarer.campaign.CampaignEngine engine = null;
            if (engine != null) {
                engine.addScript(this);
                engine.removeScript(this);
                engine.addTransientScript(this);
                engine.removeTransientScript(this);
            }
        }
    }

    private static final class ScriptListMutatorChild extends ScriptListMutator { }

    private static void uiApiAndHelperStaysMain() {
        ScriptThreadPolicy.resetForTests();
        try {
            check(ScriptThreadPolicy.requiresMainThread(UiApiScript.class), "UI-API script must be main-thread only");
            check(ScriptThreadPolicy.requiresMainThread(InputApiScript.class), "input-API script must be main-thread only");
            check(ScriptThreadPolicy.requiresMainThread(HelperUiScript.class), "script calling same-origin UI helper must be main-thread only");
            check(!ScriptThreadPolicy.requiresMainThread(SafeHelperScript.class), "script calling plain helper must stay parallel-eligible");
            check(!ScriptThreadPolicy.requiresMainThread(CountingScript.class), "plain script must stay parallel-eligible");
        } finally {
            ScriptThreadPolicy.resetForTests();
        }
    }

    private static final class UiApiScript implements EveryFrameScript {
        private UIPanelAPI panel;
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) { }
    }

    private static final class InputApiScript implements EveryFrameScript {
        private InputEventAPI event;
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) { }
    }

    private static final class HelperUiScript implements EveryFrameScript {
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) { if (amount < 0f) UiHelper.touch(); }
    }

    private static final class UiHelper {
        private UIPanelAPI panel;
        static void touch() { }
    }

    private static final class SafeHelperScript implements EveryFrameScript {
        @Override public boolean isDone() { return false; }
        @Override public boolean runWhilePaused() { return false; }
        @Override public void advance(final float amount) { if (amount < 0f) SafeHelper.touch(); }
    }

    private static final class SafeHelper {
        static void touch() { }
    }

    private static final class SlowBuff implements BuffManagerAPI.Buff {
        final AtomicInteger active = new AtomicInteger();
        final AtomicInteger max = new AtomicInteger();
        final AtomicInteger advances = new AtomicInteger();
        @Override public void apply(final FleetMemberAPI member) { }
        @Override public String getId() { return "slow"; }
        @Override public boolean isExpired() { return false; }
        @Override public void advance(final float amount) {
            int current = active.incrementAndGet();
            max.accumulateAndGet(current, Math::max);
            advances.incrementAndGet();
            sleepQuietly(2L);
            active.decrementAndGet();
        }
    }

    private static final class GuardLoader extends ClassLoader {
        private final List<Class<?>> defined = new ArrayList<Class<?>>();
        GuardLoader(final ClassLoader parent) { super(parent); }
        Class<?> define(final String name, final byte[] bytes) {
            Class<?> type = defineClass(name, bytes, 0, bytes.length);
            defined.add(type);
            return type;
        }
        void resolve() {
            for (Class<?> type : defined) resolveClass(type);
        }
    }
}
