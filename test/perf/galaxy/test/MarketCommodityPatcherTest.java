package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.MarketCommodityPatcher;

public final class MarketCommodityPatcherTest {
    private MarketCommodityPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("market commodity patch: advance shape", MarketCommodityPatcherTest::shape);
    }

    private static void shape() {
        byte[] original = readClass("com/fs/starfarer/campaign/econ/Market");
        byte[] patched = MarketCommodityPatcher.patch(original);
        check(patched != null && patched.length > 0, "market commodity patch returned no class");
        MethodNode method = findMethod(parse(patched), "advance", "(F)V");
        check(method != null, "Market.advance missing after patch");
        check(hasCall(method, "perf/galaxy/parallel/CommodityBatch", "advanceCommodities"),
                "commodity helper call missing");
        check(!hasCall(method, "com/fs/starfarer/campaign/econ/CommodityOnMarket", "reapplyEventMod"),
                "old commodity loop still present");
    }

    private static ClassNode parse(byte[] bytes) {
        ClassNode node = new ClassNode();
        new org.objectweb.asm.ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static boolean hasCall(MethodNode method, String owner, String name) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) insn;
            if (owner.equals(call.owner) && name.equals(call.name)) {
                return true;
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
            ZipEntry entry = zip.getEntry(internalName + ".class");
            if (entry == null) {
                throw new IllegalStateException("class missing: " + internalName);
            }
            try (InputStream input = zip.getInputStream(entry)) {
                return Objects.requireNonNull(input.readAllBytes());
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
