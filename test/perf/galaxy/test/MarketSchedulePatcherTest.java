package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.MarketSchedulePatcher;

public final class MarketSchedulePatcherTest {
    private MarketSchedulePatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("market schedule patch: Economy shape", MarketSchedulePatcherTest::shape);
    }

    private static void shape() {
        byte[] original = readClass("com/fs/starfarer/campaign/econ/Economy");
        byte[] patched = MarketSchedulePatcher.patch(original);
        check(patched != null && patched.length > 0, "market schedule patch returned no class");
        ClassNode node = new ClassNode();
        new ClassReader(patched).accept(node, 0);
        MethodNode method = findMethod(node, "advance", "(F)V");
        check(method != null, "Economy.advance missing after patch");
        check(hasCall(method, "perf/galaxy/schedule/MarketBatch", "beginFrame"),
                "MarketBatch.beginFrame call missing");
        check(hasCall(method, "perf/galaxy/schedule/MarketBatch", "amountForFrame"),
                "MarketBatch.amountForFrame call missing");
        check(hasCall(method, "com/fs/starfarer/campaign/econ/Economy", "getMarkets"),
                "getMarkets call missing");
    }

    private static boolean hasCall(MethodNode method, String owner, String name) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (owner.equals(call.owner) && name.equals(call.name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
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
            throw new IllegalStateException("cannot read " + internalName, failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
