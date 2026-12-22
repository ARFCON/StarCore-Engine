package perf.galaxy.compat;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

import perf.galaxy.agent.CompatTransformerPolicy;
import perf.galaxy.agent.GenirBatchTransformer;
import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.Verdict;
import perf.galaxy.batch.BatchPhase;
import perf.galaxy.batch.FrameBatch;
import perf.galaxy.batch.FrameStage;
import perf.galaxy.batch.StageOutcome;
import perf.galaxy.convert.ConverterCompat;
import perf.galaxy.parallel.PerfRuntime;
import perf.galaxy.test.TestRunner;

/** Offline T7 render/agent, T8 converter, and partial T5/T6 consumer-gate coverage. */
public final class CompatIntegrationTest {
    private static final String FRAME = "com/genir/renderer/bridge/context/Frame";

    private CompatIntegrationTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("compat T7 render feature yields skip agent transformers", CompatIntegrationTest::renderFeatureSkip);
        runner.run("compat T7 render denyBatchClasses guard generated only when needed", CompatIntegrationTest::renderDenyGuard);
        runner.run("compat T8 converter feature yield decisions", CompatIntegrationTest::converterFeatureYield);
        runner.run("compat T8 converter disable/yield patch policy", CompatIntegrationTest::converterPatchPolicy);
        runner.run("compat T8 converter CLI check and patch marker", CompatIntegrationTest::converterCli);
        runner.run("compat T8 agent patch hook deny", CompatIntegrationTest::agentPatchHook);
        runner.run("compat T8 agent premain yield/patch skip logged", CompatIntegrationTest::agentSmokeYield);
        runner.run("compat T5 parallel feature yields fall back serial", CompatIntegrationTest::parallelYieldSerial);
        runner.run("compat T6 FrameBatch static deny stages/phases", CompatIntegrationTest::frameBatchPolicy);
        runner.run("compat T6 FrameBatch campaign.parallel yield", CompatIntegrationTest::frameBatchYield);
        runner.run("compat T6 FrameBatch batch hook deny on main thread", CompatIntegrationTest::frameBatchHook);
    }

    private static void renderFeatureSkip() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String extra = "\"yields\":[\"render.genir-batch\"],"
                    + "\"render\":{\"yieldFeatures\":[\"render.frame-probe\"]},"
                    + "\"patches\":{\"disableTransform\":[\"ignored\"],\"disableTransforms\":[\"CompactStatMapClassTransformer\"],\"disable\":[\"SomeTransformer\"]}";
            CompatTestSupport.writeMod(mods, "render.mod", "render.mod", CompatTestSupport.declaration("render.mod", extra));
            CompatTestSupport.writeEnabled(mods, "render.mod");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTransformerPolicy.Decision genir = CompatTransformerPolicy.decide("GenirBatchTransformer");
            CompatTestSupport.check(!genir.register() && genir.reason().equals("YIELDED_TO_MOD:render.mod"), "genir skip reason");
            CompatTestSupport.check(!CompatTransformerPolicy.decide("RenderProbeTransformer").register(), "render probe skipped");
            CompatTestSupport.check(!CompatTransformerPolicy.decide("FrameProbeTransformer").register(), "frame probe skipped");
            CompatTestSupport.check(!CompatTransformerPolicy.decide("ContrailRenderTransformer").register(), "contrail render probe skipped");
            CompatTestSupport.check(CompatTransformerPolicy.decide("MemoryAdvanceTransformer").register(), "memory probe unaffected by render yield");
            CompatTestSupport.check(CompatTransformerPolicy.decide("ManagerProbeTransformer").register(), "manager probe unaffected");
            CompatTestSupport.check(CompatTransformerPolicy.decide("FpsDisplayTransformer").register(), "general agent transformer stays");
            CompatTransformerPolicy.Decision stat = CompatTransformerPolicy.decide("CompactStatMapClassTransformer");
            CompatTestSupport.check(!stat.register() && stat.reason().equals("PATCH_POLICY_DISABLED"), "disableTransforms skip");
            CompatTransformerPolicy.Decision other = CompatTransformerPolicy.decide("SomeTransformer");
            CompatTestSupport.check(!other.register() && other.reason().equals("PATCH_POLICY_DISABLED"), "disablePatches also matches transformer id");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void renderDenyGuard() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String extra = "\"render\":{\"denyBatchClasses\":[\"cmd.Bad\",\"bad.*\"],\"allowBatchClasses\":[\"cmd.Allowed\"]}";
            CompatTestSupport.writeMod(mods, "cmd.mod", "cmd.mod", CompatTestSupport.declaration("cmd.mod", extra));
            CompatTestSupport.writeEnabled(mods, "cmd.mod");
            byte[] original = resource("com/genir/renderer/bridge/context/Frame.class");
            if (original == null) throw new AssertionError("missing Frame class on test classpath");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTestSupport.check(CompatRuntime.isRenderClassDenied("cmd.Bad"), "exact render deny");
            CompatTestSupport.check(CompatRuntime.isRenderClassDenied("bad.pkg.Other"), "wildcard render deny");
            CompatTestSupport.check(!CompatRuntime.isRenderClassDenied("cmd.Allowed"), "allow list does not add deny");
            CompatTestSupport.check(CompatRuntime.allowRenderCommand("cmd.Bad") == Verdict.DENY, "render admission denies");
            CompatTestSupport.check(CompatRuntime.hasRenderClassDenies(), "guard needed signal");
            byte[] guarded = GenirBatchTransformer.patchFrame(original);
            if (guarded == null) throw new AssertionError("guarded Frame patch failed");
            ClassNode node = read(guarded);
            MethodNode one = method(node, "add", "(Lcom/genir/renderer/bridge/interfaces/GLCommand;)V");
            MethodNode args = method(node, "add", "(Lcom/genir/renderer/bridge/interfaces/GLCommand;FFFF)V");
            CompatTestSupport.check(one != null && args != null, "wrappers present");
            CompatTestSupport.check(hasCall(one, "perf/galaxy/compat/CompatRuntime", "isRenderClassDenied"), "one-arg wrapper has compat guard");
            CompatTestSupport.check(hasCall(args, "perf/galaxy/compat/CompatRuntime", "isRenderClassDenied"), "args wrapper has compat guard");
            CompatTestSupport.check(hasCall(one, FRAME, "rawAdd") && hasCall(args, FRAME, "rawAdd"), "denied path falls back to rawAdd");
            CompatTestSupport.check(hasCall(one, "perf/galaxy/render/GenirCommandBatcher", "append"), "normal path keeps batcher append");
            CompatTestSupport.check(hasCall(one, "perf/galaxy/render/GenirCommandBatcher", "flush"), "denied path flushes batch first");
            CompatRuntime.resetForTests();
            CompatTestSupport.check(!CompatRuntime.hasRenderClassDenies(), "default guard signal off");
            byte[] plain = GenirBatchTransformer.patchFrame(original);
            if (plain == null) throw new AssertionError("plain Frame patch failed");
            ClassNode plainNode = read(plain);
            MethodNode plainOne = method(plainNode, "add", "(Lcom/genir/renderer/bridge/interfaces/GLCommand;)V");
            CompatTestSupport.check(plainOne != null, "plain wrapper present");
            CompatTestSupport.check(!hasCall(plainOne, "perf/galaxy/compat/CompatRuntime", "isRenderClassDenied"), "default wrapper has zero compat check");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void converterFeatureYield() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            CompatTestSupport.writeMod(mods, "conv.mod", "conv.mod", CompatTestSupport.declaration("conv.mod",
                    "\"yields\":[\"converter.collision-grid\",\"converter.market\"]"));
            CompatTestSupport.writeEnabled(mods, "conv.mod");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            ConverterCompat.Skip collision = ConverterCompat.skipFor("com/fs/starfarer/combat/E/G", "collision-bvh");
            CompatTestSupport.check(collision != null && collision.yielded(), "collision target yielded");
            CompatTestSupport.check("conv.mod".equals(collision.modId()), "yield owner");
            CompatTestSupport.check("yielded.collision-bvh=conv.mod".equals(collision.markerLine()), "collision marker");
            String collisionOut = ConverterCompat.outputLine("com/fs/starfarer/combat/E/G", collision);
            CompatTestSupport.check(collisionOut.startsWith("YIELDED_TO_MOD ") && collisionOut.contains("by=conv.mod"), "converter output prefix");
            ConverterCompat.Skip market = ConverterCompat.skipFor("com/fs/starfarer/campaign/econ/Market", "parallel");
            CompatTestSupport.check(market != null && "yielded.parallel=conv.mod".equals(market.markerLine()), "market patch yielded");
            ConverterCompat.Skip economy = ConverterCompat.skipFor("com/fs/starfarer/campaign/econ/Economy", "schedule");
            CompatTestSupport.check(economy != null && "yielded.schedule=conv.mod".equals(economy.markerLine()), "economy patch yielded");
            CompatTestSupport.check(ConverterCompat.skipFor("com/fs/starfarer/prototype/Utils", "fastmath-normalize-angle") == null, "unrelated target unaffected");
            CompatTestSupport.check(CompatTransformerPolicy.decide("GenirBatchTransformer").register(), "converter feature yield does not skip render transformer");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void converterPatchPolicy() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String extra = "\"patches\":{\"disable\":[\"fastmath-normalize-angle\"],"
                    + "\"yield\":[{\"feature\":\"fastxml-reader\",\"by\":\"owner.mod\"}]}";
            CompatTestSupport.writeMod(mods, "conv.mod", "conv.mod", CompatTestSupport.declaration("conv.mod", extra));
            CompatTestSupport.writeEnabled(mods, "conv.mod");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            ConverterCompat.Skip disabled = ConverterCompat.skipFor("com/fs/starfarer/prototype/Utils", "fastmath-normalize-angle");
            CompatTestSupport.check(disabled != null && disabled.yielded(), "disabled target still contributes marker");
            CompatTestSupport.check("conv.mod".equals(disabled.modId()), "disable owner recorded");
            CompatTestSupport.check("yielded.fastmath-normalize-angle=conv.mod".equals(disabled.markerLine()), "disable marker id");
            CompatTestSupport.check("DISABLED_BY_PATCH_POLICY".equals(disabled.reason()), "disable reason");
            ConverterCompat.Skip yielded = ConverterCompat.skipFor("com/fs/starfarer/campaign/save/CampaignGameManager$5", "fastxml-reader");
            CompatTestSupport.check(yielded != null && "owner.mod".equals(yielded.modId()), "yield by resolves to declaring by field");
            CompatTestSupport.check("yielded.fastxml-reader=owner.mod".equals(yielded.markerLine()), "yield marker uses by value");
            CompatTestSupport.check("YIELDED_BY_PATCH_POLICY".equals(yielded.reason()), "yield reason");
            CompatTestSupport.check(ConverterCompat.skipFor("com/fs/starfarer/combat/E/G", "collision-bvh") == null, "enabled target not skipped");
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void converterCli() {
        Path mods = CompatTestSupport.newModsDir();
        Path work = null;
        try {
            CompatTestSupport.writeMod(mods, "conv.cli", "conv.cli", CompatTestSupport.declaration("conv.cli",
                    "\"patches\":{\"disable\":[\"index\"]}"));
            CompatTestSupport.writeEnabled(mods, "conv.cli");
            String coreDir = System.getProperty("starsector.core");
            if (coreDir == null || coreDir.isEmpty()) throw new AssertionError("starsector.core property required");
            Path coreJar = Paths.get(coreDir).resolve("starfarer_obf.jar");
            if (!Files.isRegularFile(coreJar)) throw new AssertionError("missing original core jar for converter fixture");
            List<String> check = runConverter(mods, "check", "--jar", coreJar.toString(), "--profile", "safe");
            String checkText = String.join("\n", check);
            CompatTestSupport.check(checkText.contains("YIELDED_TO_MOD com/fs/starfarer/campaign/BaseLocation patch=index by=conv.cli"), "CLI check BaseLocation yield line");
            CompatTestSupport.check(checkText.contains("YIELDED_TO_MOD com/fs/starfarer/campaign/CampaignEngine patch=index by=conv.cli"), "CLI check CampaignEngine yield line");
            CompatTestSupport.check(checkText.contains("YIELDED_TO_MOD com/fs/starfarer/campaign/StarSystem patch=index by=conv.cli"), "CLI check StarSystem yield line");
            CompatTestSupport.check(checkText.contains("CHECK requiredOk=0/0"), "yielded required targets excluded from denominator");
            work = Files.createTempDirectory("galaxy-compat-converter-");
            Path copy = work.resolve("starfarer_obf.jar");
            Files.copy(coreJar, copy);
            List<String> patch = runConverter(mods, "patch", "--jar", copy.toString(), "--profile", "safe");
            String patchText = String.join("\n", patch);
            CompatTestSupport.check(patchText.contains("YIELDED_TO_MOD com/fs/starfarer/campaign/BaseLocation patch=index by=conv.cli"), "CLI patch yield line");
            CompatTestSupport.check(patchText.contains("PATCHED "), "CLI patch completed");
            String marker = entryText(copy, "perf/galaxy/converter.info");
            CompatTestSupport.check(marker.contains("yielded.index=conv.cli"), "marker persisted yielded.index");
            byte[] original = entryBytes(coreJar, "com/fs/starfarer/campaign/BaseLocation.class");
            byte[] after = entryBytes(copy, "com/fs/starfarer/campaign/BaseLocation.class");
            CompatTestSupport.check(Arrays.equals(original, after), "yielded target class bytes untouched");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
            CompatTestSupport.deleteTree(work);
        }
    }

    private static void agentPatchHook() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            CompatTestSupport.writeMod(mods, "hook.mod", "hook.mod",
                    "{\"schemaVersion\":1,\"id\":\"hook.mod\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\"}");
            String body = "public String id() { return \"hook.mod\"; }\n"
                    + "public String version() { return \"1.0.0\"; }\n"
                    + "public String apiVersion() { return \"1.0\"; }\n"
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { host.hooks().patch((patchId, className) -> \"LayeredRendererTransformer\".equals(patchId) ? perf.galaxy.api.Verdict.DENY : perf.galaxy.api.Verdict.ALLOW); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("hook.mod"), "adapter.jar", List.of("fixture.PatchHookAdapter"),
                    List.of(CompatTestSupport.adapterSource("fixture", "PatchHookAdapter", body)), true);
            CompatTestSupport.writeEnabled(mods, "hook.mod");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            CompatTransformerPolicy.Decision denied = CompatTransformerPolicy.decide("LayeredRendererTransformer");
            CompatTestSupport.check(!denied.register() && "PATCH_HOOK_DENY".equals(denied.reason()), "patch hook deny skips transformer");
            CompatTestSupport.check(CompatTransformerPolicy.decide("CompactStatMapClassTransformer").register(), "patch hook allow keeps transformer");
            CompatTestSupport.check(CompatTransformerPolicy.decide("GenirBatchTransformer").register(), "patch hook unrelated class stays");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void agentSmokeYield() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String extra = "\"yields\":[\"render.genir-batch\",\"render.frame-probe\"],"
                    + "\"patches\":{\"disableTransforms\":[\"FpsDisplayTransformer\"]}";
            CompatTestSupport.writeMod(mods, "agent.yield", "agent.yield", CompatTestSupport.declaration("agent.yield", extra));
            CompatTestSupport.writeEnabled(mods, "agent.yield");
            Path agentJar = Paths.get("dist", "galaxy-agent.jar").toAbsolutePath();
            if (!Files.isRegularFile(agentJar)) throw new AssertionError("missing built agent jar: " + agentJar);
            Path logDir = mods.getParent().resolve("agent-logs");
            Files.createDirectories(logDir);
            List<String> command = new ArrayList<String>();
            Path java = Paths.get(System.getProperty("java.home"), "bin", "java.exe");
            command.add(Files.isRegularFile(java) ? java.toString() : "java");
            command.add("-Dstarsector.galaxy.kernel=shadow");
            command.add("-Dstarsector.galaxy.probe=true");
            command.add("-Dstarsector.galaxy.compat=default");
            command.add("-Dstarsector.galaxy.diagnostics.hotspotProbe=true");
            command.add("-Dstarsector.galaxy.modsDir=" + mods.toAbsolutePath());
            command.add("-Dcom.fs.starfarer.settings.paths.logs=" + logDir.toAbsolutePath());
            command.add("-javaagent:" + agentJar);
            command.add("-cp");
            command.add(System.getProperty("java.class.path"));
            command.add("perf.galaxy.test.AgentSmokeMain");
            command.add("com.fs.starfarer.campaign.BaseLocation");
            ProcessBuilder builder = new ProcessBuilder(command);
            builder.redirectErrorStream(true);
            Process process = builder.start();
            String output;
            try (InputStream input = process.getInputStream()) {
                output = new String(input.readAllBytes(), StandardCharsets.UTF_8);
            }
            int exit = process.waitFor();
            if (exit != 0) throw new AssertionError("agent smoke child exit=" + exit + " output=" + output);
            CompatTestSupport.check(output.contains("AGENT_CLASS_LOAD_OK=com.fs.starfarer.campaign.BaseLocation"), "agent smoke class loaded");
            Path logFile = logDir.resolve("galaxy-agent.log");
            if (!Files.isRegularFile(logFile)) throw new AssertionError("galaxy-agent.log missing");
            String log = new String(Files.readAllBytes(logFile), StandardCharsets.UTF_8);
            CompatTestSupport.check(log.contains("COMPAT_TRANSFORMER_SKIPPED id=GenirBatchTransformer reason=YIELDED_TO_MOD:agent.yield"), "agent skips GenirBatchTransformer");
            CompatTestSupport.check(log.contains("COMPAT_TRANSFORMER_SKIPPED id=RenderProbeTransformer reason=YIELDED_TO_MOD:agent.yield"), "agent skips RenderProbeTransformer");
            CompatTestSupport.check(log.contains("COMPAT_TRANSFORMER_SKIPPED id=FpsDisplayTransformer reason=PATCH_POLICY_DISABLED"), "agent skips disabled transform");
            CompatTestSupport.check(log.contains("COMPAT_FEATURE render.genir-batch=YIELDED_TO_MOD:agent.yield"), "effective feature report in agent log");
            CompatTestSupport.check(log.contains("transformer installed"), "agent install log still present");
            CompatTestSupport.check(!log.contains("genir batch frame patch"), "skipped genir transformer never ran");
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void parallelYieldSerial() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            CompatTestSupport.writeMod(mods, "par.mod", "par.mod", CompatTestSupport.declaration("par.mod",
                    "\"yields\":[\"campaign.parallel\",\"campaign.market.parallel\",\"combat.ai.parallel\"]"));
            CompatTestSupport.writeEnabled(mods, "par.mod");
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, null);
            AtomicInteger calls = new AtomicInteger();
            Throwable failure = PerfRuntime.forEachCatching("aggressive-market", 64, 1, 1, index -> {
                if (PerfRuntime.isWorkerThread()) throw new AssertionError("yielded campaign phase ran on worker");
                calls.incrementAndGet();
            });
            CompatTestSupport.check(failure == null && calls.get() == 64, "aggressive-market executed serially on main");
            AtomicInteger combatCalls = new AtomicInteger();
            Throwable combatFailure = PerfRuntime.forEachCatching("combat-ai", 64, 1, 1, index -> {
                if (PerfRuntime.isWorkerThread()) throw new AssertionError("yielded combat phase ran on worker");
                combatCalls.incrementAndGet();
            });
            CompatTestSupport.check(combatFailure == null && combatCalls.get() == 64, "combat-ai executed serially on main");
        } finally {
            PerfRuntime.resetMetrics();
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void frameBatchPolicy() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            String extra = "\"batch\":{\"denyStages\":[\"ECONOMY\"],\"denyPhases\":[\"MARKET\"]}";
            CompatTestSupport.writeMod(mods, "batch.mod", "batch.mod", CompatTestSupport.declaration("batch.mod", extra));
            CompatTestSupport.writeEnabled(mods, "batch.mod");
            List<String> logs = new ArrayList<String>();
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            List<String> items = List.of("a", "b", "c");
            AtomicInteger deniedCalls = new AtomicInteger();
            FrameBatch.begin();
            FrameBatch.add(FrameStage.ECONOMY, BatchPhase.MARKET, items, index -> deniedCalls.incrementAndGet());
            StageOutcome deniedOutcome = FrameBatch.commit(FrameStage.ECONOMY);
            CompatTestSupport.check(deniedOutcome.isEmpty() && deniedCalls.get() == 0, "denied phase skipped with cleared gate");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_BATCH_SKIPPED stage=ECONOMY phase=MARKET reason=BATCH_POLICY_DENY"), "denied phase logged");
            AtomicInteger allowedCalls = new AtomicInteger();
            FrameBatch.add(FrameStage.PEOPLE, BatchPhase.FLEET, items, index -> allowedCalls.incrementAndGet());
            StageOutcome allowedOutcome = FrameBatch.commit(FrameStage.PEOPLE);
            CompatTestSupport.check(!allowedOutcome.isEmpty() && allowedCalls.get() == items.size(), "allowed phase still runs");
            FrameBatch.begin();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            FrameBatch.begin();
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void frameBatchYield() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            CompatTestSupport.writeMod(mods, "yield.mod", "yield.mod", CompatTestSupport.declaration("yield.mod",
                    "\"yields\":[\"campaign.parallel\"]"));
            CompatTestSupport.writeEnabled(mods, "yield.mod");
            List<String> logs = new ArrayList<String>();
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            AtomicInteger calls = new AtomicInteger();
            FrameBatch.begin();
            FrameBatch.add(FrameStage.PEOPLE, BatchPhase.PEOPLE, List.of("x", "y"), index -> calls.incrementAndGet());
            StageOutcome outcome = FrameBatch.commit(FrameStage.PEOPLE);
            CompatTestSupport.check(outcome.isEmpty() && calls.get() == 0, "campaign.parallel yield skips FrameBatch work");
            CompatTestSupport.check(CompatTestSupport.anyContains(logs, "COMPAT_BATCH_SKIPPED stage=PEOPLE phase=PEOPLE reason=YIELDED_TO_MOD:yield.mod"), "yield skip log");
            FrameBatch.begin();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            FrameBatch.begin();
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static void frameBatchHook() {
        Path mods = CompatTestSupport.newModsDir();
        try {
            CompatTestSupport.writeMod(mods, "batch.hook", "batch.hook",
                    "{\"schemaVersion\":1,\"id\":\"batch.hook\",\"version\":\"1.0.0\",\"apiVersion\":\"1.0\",\"adapterJar\":\"adapter.jar\"}");
            String body = "private final Thread mainThread = Thread.currentThread();\n"
                    + "public String id() { return \"batch.hook\"; }\n"
                    + "public String version() { return \"1.0.0\"; }\n"
                    + "public String apiVersion() { return \"1.0\"; }\n"
                    + "public void onRegister(perf.galaxy.api.GalaxyHost host) { host.hooks().batch((stage, phase, items) -> Thread.currentThread() == mainThread && \"ECONOMY\".equals(stage) && \"FLEET\".equals(phase) ? perf.galaxy.api.Verdict.DENY : perf.galaxy.api.Verdict.ALLOW); }\n";
            CompatTestSupport.compileAdapterJar(mods.resolve("batch.hook"), "adapter.jar", List.of("fixture.BatchHookAdapter"),
                    List.of(CompatTestSupport.adapterSource("fixture", "BatchHookAdapter", body)), true);
            CompatTestSupport.writeEnabled(mods, "batch.hook");
            List<String> logs = new ArrayList<String>();
            CompatRuntime.initForDirectory(mods, CompatMode.DEFAULT, logs::add);
            AtomicInteger calls = new AtomicInteger();
            FrameBatch.begin();
            FrameBatch.add(FrameStage.ECONOMY, BatchPhase.FLEET, List.of("a"), index -> calls.incrementAndGet());
            StageOutcome denied = FrameBatch.commit(FrameStage.ECONOMY);
            CompatTestSupport.check(denied.isEmpty() && calls.get() == 0, "batch hook deny skips stage");
            AtomicInteger allowed = new AtomicInteger();
            FrameBatch.add(FrameStage.PEOPLE, BatchPhase.PEOPLE, List.of("a", "b"), index -> allowed.incrementAndGet());
            StageOutcome allowedOutcome = FrameBatch.commit(FrameStage.PEOPLE);
            CompatTestSupport.check(!allowedOutcome.isEmpty() && allowed.get() == 2, "batch hook allow runs stage");
            FrameBatch.begin();
        } catch (Exception failure) {
            throw new AssertionError(failure);
        } finally {
            FrameBatch.begin();
            CompatRuntime.resetForTests();
            CompatTestSupport.cleanup(mods);
        }
    }

    private static List<String> runConverter(Path modsDir, String... args) throws Exception {
        List<String> command = new ArrayList<String>();
        Path java = Paths.get(System.getProperty("java.home"), "bin", "java.exe");
        command.add(Files.isRegularFile(java) ? java.toString() : "java");
        command.add("-Dstarsector.galaxy.modsDir=" + modsDir.toAbsolutePath());
        command.add("-cp");
        command.add(System.getProperty("java.class.path"));
        command.add("perf.galaxy.convert.GalaxyJarConverter");
        for (String arg : args) command.add(arg);
        ProcessBuilder builder = new ProcessBuilder(command);
        builder.redirectErrorStream(true);
        Process process = builder.start();
        String output;
        try (InputStream input = process.getInputStream()) {
            output = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        int exit = process.waitFor();
        List<String> lines = new ArrayList<String>(Arrays.asList(output.split("\r?\n")));
        if (exit != 0) {
            throw new AssertionError("converter process failed exit=" + exit + " output=" + output);
        }
        return lines;
    }

    private static String entryText(Path jar, String name) throws Exception {
        return new String(entryBytes(jar, name), StandardCharsets.UTF_8);
    }

    private static byte[] entryBytes(Path jar, String name) throws Exception {
        try (JarFile file = new JarFile(jar.toFile())) {
            JarEntry entry = file.getJarEntry(name);
            if (entry == null) throw new AssertionError("missing jar entry " + name);
            try (InputStream input = file.getInputStream(entry)) {
                return input.readAllBytes();
            }
        }
    }

    private static byte[] resource(String name) throws Exception {
        try (InputStream input = ClassLoader.getSystemResourceAsStream(name)) {
            return input == null ? null : input.readAllBytes();
        }
    }

    private static ClassNode read(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static MethodNode method(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) return method;
        }
        return null;
    }

    private static boolean hasCall(MethodNode method, String owner, String name) {
        for (AbstractInsnNode insn : method.instructions) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (owner.equals(call.owner) && name.equals(call.name)) return true;
            }
        }
        return false;
    }
}
