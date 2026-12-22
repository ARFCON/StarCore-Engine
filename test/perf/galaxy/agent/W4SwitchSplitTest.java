package perf.galaxy.agent;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.render.GenirCommandBatcher;
import perf.galaxy.test.TestRunner;

/** W4 offline tests for the hotspotProbe feature/diagnostic split and Genir status logging. */
public final class W4SwitchSplitTest {
    private static final String[] SWITCH_KEYS = new String[] {
        FeatureSwitches.LEGACY_HOTSPOT_PROBE,
        FeatureSwitches.FEATURE_MEMORY_ADVANCE_FAST_PATH,
        FeatureSwitches.FEATURE_CONTRAIL_ALPHA_SKIP,
        FeatureSwitches.FEATURE_CONTRAIL_SCRATCH,
        FeatureSwitches.FEATURE_MARKET_SKIP_GATE,
        FeatureSwitches.DIAGNOSTICS_HOTSPOT_PROBE
    };
    private static final String LOG_KEY = "com.fs.starfarer.settings.paths.logs";
    private static final String MEMORY_CLASS = "com/fs/starfarer/campaign/rules/Memory";
    private static final String MARKET_CLASS = "com/fs/starfarer/campaign/econ/Market";
    private static final String CONTRAIL_CLASS = "com/fs/starfarer/campaign/fleet/ContrailEngineV2";
    private static final String GENIR_FRAME = "com/genir/renderer/bridge/context/Frame";

    private W4SwitchSplitTest() { }

    public static void register(final TestRunner runner) {
        runner.run("w4 switches: feature keys default on and diagnostics default off", W4SwitchSplitTest::defaults);
        runner.run("w4 switches: legacy hotspotProbe compatibility and explicit overrides", W4SwitchSplitTest::legacyCompatibility);
        runner.run("w4 market skip gate: installed without diagnostics and decoupled from legacy probe", W4SwitchSplitTest::marketGateOnly);
        runner.run("w4 memory/contrail patches: diagnostics calls are optional", W4SwitchSplitTest::probeCallsOptional);
        runner.run("w4 genir: version/patch status and Kinds startup audit are logged", W4SwitchSplitTest::genirAudit);
    }

    private static void defaults() {
        withCleanSwitches(() -> {
            check(FeatureSwitches.memoryAdvanceFastPath(), "memory fastpath default on");
            check(FeatureSwitches.contrailAlphaSkip(), "contrail alpha skip default on");
            check(FeatureSwitches.contrailScratch(), "contrail scratch default on");
            check(FeatureSwitches.marketSkipGate(), "market skip gate default on");
            check(!FeatureSwitches.diagnosticsHotspot(), "hotspot diagnostics default off");
        });
    }

    private static void legacyCompatibility() {
        withCleanSwitches(() -> {
            System.setProperty(FeatureSwitches.LEGACY_HOTSPOT_PROBE, "false");
            check(!FeatureSwitches.memoryAdvanceFastPath(), "legacy false opts out memory fastpath");
            check(!FeatureSwitches.contrailAlphaSkip(), "legacy false opts out contrail alpha skip");
            check(!FeatureSwitches.contrailScratch(), "legacy false opts out contrail scratch");
            check(!FeatureSwitches.diagnosticsHotspot(), "legacy false keeps diagnostics off");
            check(FeatureSwitches.marketSkipGate(), "legacy false must not remove market skip gate");

            System.setProperty(FeatureSwitches.FEATURE_MEMORY_ADVANCE_FAST_PATH, "true");
            check(FeatureSwitches.memoryAdvanceFastPath(), "explicit feature overrides legacy false");
            System.setProperty(FeatureSwitches.FEATURE_CONTRAIL_ALPHA_SKIP, "true");
            check(FeatureSwitches.contrailAlphaSkip(), "explicit contrail feature overrides legacy false");
            System.setProperty(FeatureSwitches.FEATURE_CONTRAIL_SCRATCH, "true");
            check(FeatureSwitches.contrailScratch(), "explicit scratch feature overrides legacy false");
            System.setProperty(FeatureSwitches.DIAGNOSTICS_HOTSPOT_PROBE, "true");
            check(FeatureSwitches.diagnosticsHotspot(), "explicit diagnostics key overrides legacy false");
            System.setProperty(FeatureSwitches.FEATURE_MARKET_SKIP_GATE, "false");
            check(!FeatureSwitches.marketSkipGate(), "explicit market gate opt-out");
        });
        withCleanSwitches(() -> {
            System.setProperty(FeatureSwitches.LEGACY_HOTSPOT_PROBE, "true");
            check(FeatureSwitches.diagnosticsHotspot(), "legacy true enables diagnostics for compatibility");
            check(FeatureSwitches.memoryAdvanceFastPath() && FeatureSwitches.contrailAlphaSkip()
                    && FeatureSwitches.contrailScratch() && FeatureSwitches.marketSkipGate(), "legacy true keeps behaviour on");
            System.setProperty(FeatureSwitches.DIAGNOSTICS_HOTSPOT_PROBE, "false");
            check(!FeatureSwitches.diagnosticsHotspot(), "explicit diagnostics false overrides legacy true");
        });
    }

    private static void marketGateOnly() {
        try {
            byte[] original = gameClass(MARKET_CLASS);
            if (original == null) throw new AssertionError("missing Market class: " + MARKET_CLASS);
            byte[] gateOnly = MarketAdvanceProbeTransformer.patch(original, true, false);
            check(gateOnly != null, "gate-only patch must succeed");
            MethodNode gate = method(gateOnly, "advance", "(F)V");
            check(hasCall(gate, "perf/galaxy/campaign/AggressiveMarketBatch", "skipIfPreAdvanced"), "gate call present");
            check(!hasCall(gate, "perf/galaxy/parallel/HotspotProbe", null), "gate-only has no probe call");
            check(!hasCall(gate, "java/lang/System", "nanoTime"), "gate-only has no timing");

            byte[] timingOnly = MarketAdvanceProbeTransformer.patch(original, false, true);
            check(timingOnly != null, "timing-only patch must succeed");
            MethodNode timing = method(timingOnly, "advance", "(F)V");
            check(!hasCall(timing, "perf/galaxy/campaign/AggressiveMarketBatch", "skipIfPreAdvanced"), "timing-only has no gate");
            check(hasCall(timing, "perf/galaxy/parallel/HotspotProbe", "market"), "timing-only probe call");
            check(hasCall(timing, "java/lang/System", "nanoTime"), "timing-only nanoTime");

            check(MarketAdvanceProbeTransformer.patch(original, false, false) == null, "both disabled = no patch");
            byte[] full = MarketAdvanceProbeTransformer.patch(original, true, true);
            check(full != null, "full patch must succeed");
            MethodNode fullWrapper = method(full, "advance", "(F)V");
            check(hasCall(fullWrapper, "perf/galaxy/campaign/AggressiveMarketBatch", "skipIfPreAdvanced")
                    && hasCall(fullWrapper, "perf/galaxy/parallel/HotspotProbe", "market"), "full patch has gate + probe");
        } catch (IOException failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void probeCallsOptional() {
        try {
            byte[] memory = gameClass(MEMORY_CLASS);
            if (memory == null) throw new AssertionError("missing Memory class: " + MEMORY_CLASS);
            byte[] memoryBehavior = MemoryAdvanceTransformer.patch(memory, false);
            check(memoryBehavior != null, "memory behaviour patch");
            MethodNode memoryFast = method(memoryBehavior, "advance", "(F)V");
            check(!hasCall(memoryFast, "perf/galaxy/parallel/HotspotProbe", "memoryEmpty"), "no memory probe call");
            check(hasCall(memoryFast, "java/util/List", "isEmpty"), "memory empty fastpath kept");
            byte[] memoryProbe = MemoryAdvanceTransformer.patch(memory, true);
            check(memoryProbe != null && hasCall(method(memoryProbe, "advance", "(F)V"),
                    "perf/galaxy/parallel/HotspotProbe", "memoryEmpty"), "memory probe call when enabled");

            byte[] contrail = gameClass(CONTRAIL_CLASS);
            if (contrail == null) throw new AssertionError("missing Contrail class: " + CONTRAIL_CLASS);
            MethodNode originalRender = method(contrail, "render", "(F)V");
            int originalFcmp = countOpcode(originalRender, Opcodes.FCMPL);
            byte[] contrailBehavior = ContrailRenderTransformer.patch(contrail, true, false);
            check(contrailBehavior != null, "contrail behaviour patch");
            MethodNode behaviorRender = method(contrailBehavior, "render", "(F)V");
            check(countOpcode(behaviorRender, Opcodes.FCMPL) > originalFcmp, "alpha skip guard added");
            check(!hasCall(behaviorRender, "perf/galaxy/parallel/HotspotProbe", null), "no contrail probe calls");
            check(!hasCall(behaviorRender, "java/lang/System", "nanoTime"), "no contrail timing");
            byte[] contrailTiming = ContrailRenderTransformer.patch(contrail, false, true);
            check(contrailTiming != null, "contrail timing-only patch");
            MethodNode timingRender = method(contrailTiming, "render", "(F)V");
            check(countOpcode(timingRender, Opcodes.FCMPL) == originalFcmp, "no alpha guard in timing-only");
            check(hasCall(timingRender, "perf/galaxy/parallel/HotspotProbe", "contrail"), "contrail timing probe");
            check(!hasCall(timingRender, "perf/galaxy/parallel/HotspotProbe", "contrailSkipped"), "no skip count in timing-only");
            check(ContrailRenderTransformer.patch(contrail, false, false) == null, "contrail both off = no patch");
        } catch (IOException failure) {
            throw new RuntimeException(failure);
        }
    }

    private static void genirAudit() {
        withTempLog(() -> {
            String version = GenirBatchTransformer.frVersionLabel();
            check(version != null && !version.isEmpty(), "fr version label");
            try {
                byte[] frame = gameClass(GENIR_FRAME);
                if (frame == null) throw new AssertionError("missing Frame class: " + GENIR_FRAME);
                GenirBatchTransformer transformer = new GenirBatchTransformer();
                byte[] patched = transformer.transform(null, GENIR_FRAME, null, null, frame);
                check(patched != null, "frame patched via transformer");
                check(transformer.transform(null, GENIR_FRAME, null, null, patched) == null, "second patch skipped");
                GenirCommandBatcher.auditStartup();
                String log = readLog("galaxy-agent.log");
                check(log.contains("genir batch frame patch ok version=" + version), "patch ok logged with version");
                check(log.contains("reason=ALREADY_PATCHED"), "already patched reason logged");
                check(log.contains("GENIR_BATCH kinds="), "kinds audit logged");
                if (gameClass("com/genir/renderer/bridge/commands/GL11$GlBegin") != null) {
                    check(log.contains("GENIR_BATCH kinds=READY classes=5"), "Kinds ready audit");
                } else {
                    check(log.contains("UNRESOLVED"), "Kinds unresolved audit");
                }
            } catch (IOException failure) {
                throw new RuntimeException(failure);
            }
        });
    }

    private static void withCleanSwitches(final Runnable body) {
        String[] saved = new String[SWITCH_KEYS.length];
        for (int i = 0; i < SWITCH_KEYS.length; i++) {
            saved[i] = System.getProperty(SWITCH_KEYS[i]);
            System.clearProperty(SWITCH_KEYS[i]);
        }
        try {
            body.run();
        } finally {
            for (int i = 0; i < SWITCH_KEYS.length; i++) restore(SWITCH_KEYS[i], saved[i]);
        }
    }

    private static void withTempLog(final Runnable body) {
        String old = System.getProperty(LOG_KEY);
        Path dir = null;
        try {
            dir = Files.createTempDirectory("galaxy-w4-genir-logs");
            System.setProperty(LOG_KEY, dir.toString());
            body.run();
        } catch (IOException failure) {
            throw new RuntimeException(failure);
        } finally {
            restore(LOG_KEY, old);
            if (dir != null) {
                try {
                    Files.deleteIfExists(dir.resolve("galaxy-agent.log"));
                    Files.deleteIfExists(dir);
                } catch (IOException ignored) { }
            }
        }
    }

    private static String readLog(final String name) {
        try {
            Path file = java.nio.file.Paths.get(System.getProperty(LOG_KEY, "."), name);
            return Files.isRegularFile(file) ? new String(Files.readAllBytes(file), StandardCharsets.UTF_8) : "";
        } catch (IOException failure) {
            throw new RuntimeException(failure);
        }
    }

    private static MethodNode method(final byte[] bytes, final String name, final String desc) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) return method;
        }
        throw new AssertionError("method not found: " + name + desc);
    }

    private static int countOpcode(final MethodNode method, final int opcode) {
        int count = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() == opcode) count++;
        }
        return count;
    }

    private static boolean hasCall(final MethodNode method, final String owner, final String name) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (owner.equals(call.owner) && (name == null || name.equals(call.name))) return true;
        }
        return false;
    }

    private static byte[] gameClass(final String internalName) throws IOException {
        InputStream in = ClassLoader.getSystemResourceAsStream(internalName + ".class");
        if (in == null) return null;
        try (InputStream stream = in) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int read;
            while ((read = stream.read(buffer)) >= 0) out.write(buffer, 0, read);
            return out.toByteArray();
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
