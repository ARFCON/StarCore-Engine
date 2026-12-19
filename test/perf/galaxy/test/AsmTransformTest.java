package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.GalaxyTransformer;
import perf.galaxy.probe.ProbeHooks;

public final class AsmTransformTest {
    private static final String ADVANCE_DESC = "(FLcom/fs/starfarer/util/A/new;)V";
    private static final String PROBE_OWNER = "perf/galaxy/probe/ProbeHooks";

    private AsmTransformTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("asm: probe transform BaseLocation",
                () -> verifyProbe("com/fs/starfarer/campaign/BaseLocation", "com.fs.starfarer.campaign.BaseLocation"));
        runner.run("asm: probe transform CampaignEngine",
                () -> verifyProbe("com/fs/starfarer/campaign/CampaignEngine", "com.fs.starfarer.campaign.CampaignEngine"));
        runner.run("asm: probe hook counters", AsmTransformTest::probeCounters);
    }

    private static void verifyProbe(String internalName, String binaryName) {
        byte[] original = readClass(internalName);
        byte[] patched = GalaxyTransformer.patchForProbe(internalName, original);
        check(patched != null && patched.length > 0, "probe transform returned no class for " + internalName);
        check(hasEntryProbe(patched), "probe call missing at entry for " + internalName);
        Class<?> control = new ProbeClassLoader(binaryName, original).defineTarget();
        check(binaryName.equals(control.getName()), "control class load failed for " + internalName);
        Class<?> loaded = new ProbeClassLoader(binaryName, patched).defineTarget();
        check(binaryName.equals(loaded.getName()), "patched class load failed for " + internalName);
    }

    private static void probeCounters() {
        ProbeHooks.reset();
        ProbeHooks.enter("unit");
        ProbeHooks.enter("unit");
        check(ProbeHooks.count("unit") == 2L, "probe counter must count calls");
        ProbeHooks.reset();
        check(ProbeHooks.count("unit") == 0L, "probe reset must clear counters");
    }

    private static boolean hasEntryProbe(byte[] classfile) {
        ClassNode node = new ClassNode();
        new ClassReader(classfile).accept(node, 0);
        for (MethodNode method : node.methods) {
            if (!"advance".equals(method.name) || !ADVANCE_DESC.equals(method.desc)) {
                continue;
            }
            AbstractInsnNode first = method.instructions.getFirst();
            if (!(first instanceof LdcInsnNode)) {
                return false;
            }
            AbstractInsnNode second = first.getNext();
            if (!(second instanceof MethodInsnNode)) {
                return false;
            }
            MethodInsnNode call = (MethodInsnNode) second;
            return PROBE_OWNER.equals(call.owner) && "enter".equals(call.name)
                    && "(Ljava/lang/String;)V".equals(call.desc) && call.getOpcode() == Opcodes.INVOKESTATIC;
        }
        return false;
    }

    private static byte[] readClass(String internalName) {
        String core = System.getProperty("starsector.core", "D:\\y\\E\\c\\Starsector\\starsector-core");
        Path jarPath = Paths.get(core, "starfarer_obf.jar");
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            ZipEntry entry = Objects.requireNonNull(zip.getEntry(internalName + ".class"),
                    "missing class entry: " + internalName);
            try (InputStream input = zip.getInputStream(entry)) {
                return input.readAllBytes();
            }
        } catch (IOException failure) {
            throw new IllegalStateException("cannot read " + internalName + " from " + jarPath, failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class ProbeClassLoader extends ClassLoader {
        private final String name;
        private final byte[] bytecode;

        ProbeClassLoader(String name, byte[] bytecode) {
            super(AsmTransformTest.class.getClassLoader());
            this.name = name;
            this.bytecode = bytecode;
        }

        Class<?> defineTarget() {
            Class<?> defined = defineClass(name, bytecode, 0, bytecode.length);
            resolveClass(defined);
            return defined;
        }
    }
}
