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
import perf.galaxy.agent.FpsDisplayPatcher;
import perf.galaxy.perf.AllCoreLoad;
import perf.galaxy.parallel.FrameProbe;

public final class FpsDisplayPatcherTest {
    private FpsDisplayPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("fps display: AllCore Idle label and call", FpsDisplayPatcherTest::shape);
        runner.run("fps display: all-core idle range", FpsDisplayPatcherTest::loadRange);
    }

    private static void shape() {
        byte[] original = readClass("fs.common_obf.jar", "com/fs/graphics/util/A");
        byte[] patched = FpsDisplayPatcher.patch(original);
        check(patched != null && patched.length > 0, "fps display patch returned no class");
        ClassNode node = new ClassNode();
        new ClassReader(patched).accept(node, 0);
        MethodNode method = null;
        for (MethodNode candidate : node.methods) {
            if ("super".equals(candidate.name) && "(FF)V".equals(candidate.desc)) {
                method = candidate;
            }
        }
        check(method != null, "render method missing");
        int helperCalls = 0;
        int lowCalls = 0;
        boolean oldLabel = false;
        boolean lowLabel = false;
        boolean allCoreLabel = false;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof LdcInsnNode) {
                String text = String.valueOf(((LdcInsnNode) insn).cst);
                if (text.equals("FPS: %3d, Idle: %3d%%")) oldLabel = true;
                if (text.contains("1%%Low")) lowLabel = true;
                if (text.equals("FPS: %3d, AllCore Idle: %3d%%")) allCoreLabel = true;
            }
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if ("perf/galaxy/perf/AllCoreLoad".equals(call.owner) && "remainingPercent".equals(call.name)) {
                    helperCalls++;
                }
                if ("perf/galaxy/parallel/FrameProbe".equals(call.owner) && "low1Fps".equals(call.name)) {
                    lowCalls++;
                }
            }
        }
        check(helperCalls == 1, "all-core idle display call missing: " + helperCalls);
        check(lowCalls == 0, "unexpected low1Fps display call: " + lowCalls);
        check(!oldLabel, "vanilla Idle label must be replaced by AllCore Idle");
        check(allCoreLabel, "AllCore Idle label missing: FPS: %3d, AllCore Idle: %3d%%");
        check(!lowLabel, "1%-low label must not be shown");
    }

    private static void loadRange() {
        int value = AllCoreLoad.remainingPercent();
        check(value >= 0 && value <= 100, "remainingPercent out of range: " + value);
        int low = FrameProbe.low1Fps();
        check(low >= 0 && low <= 999, "low1Fps out of range: " + low);
    }

    private static byte[] readClass(String jarName, String internalName) {
        String core = System.getProperty("starsector.core", "D:\\y\\E\\c\\Starsector\\starsector-core");
        Path jarPath = Paths.get(core, jarName);
        if (!java.nio.file.Files.isRegularFile(jarPath)) {
            jarPath = Paths.get("D:\\y\\E\\c\\Starsector\\starsector-core", jarName);
        }
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            ZipEntry entry = Objects.requireNonNull(zip.getEntry(internalName + ".class"), "missing class: " + internalName);
            try (InputStream input = zip.getInputStream(entry)) {
                return input.readAllBytes();
            }
        } catch (IOException failure) {
            throw new IllegalStateException(failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
