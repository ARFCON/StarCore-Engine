package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import perf.galaxy.agent.CommodityDirtyPatcher;
import perf.galaxy.agent.CommodityOnMarketPatcher;

public final class CommodityDirtyPatcherTest {
    private CommodityDirtyPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("commodity dirty patch: cache fields and shape", CommodityDirtyPatcherTest::shape);
    }

    private static void shape() {
        byte[] original = readClass("com/fs/starfarer/campaign/econ/CommodityOnMarket");
        byte[] fast = CommodityOnMarketPatcher.patch(original);
        check(fast != null, "commodity fastpath patch failed");
        byte[] patched = CommodityDirtyPatcher.patch(fast);
        check(patched != null && patched.length > 0, "commodity dirty patch returned no class");
        ClassNode node = new ClassNode();
        new org.objectweb.asm.ClassReader(patched).accept(node, 0);
        check(hasField(node, "perfCacheValid", "Z"), "missing perfCacheValid");
        check(hasField(node, "perfCacheQty", "F"), "missing perfCacheQty");
        check(hasField(node, "perfCacheAvailable", "F"), "missing perfCacheAvailable");
    }

    private static boolean hasField(ClassNode node, String name, String desc) {
        for (FieldNode field : node.fields) {
            if (name.equals(field.name) && desc.equals(field.desc)) {
                return true;
            }
        }
        return false;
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
