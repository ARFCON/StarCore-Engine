package perf.galaxy.test;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.BaseLocationBridgePatcher;
import perf.galaxy.agent.LocationIndexPatcher;

public final class BaseLocationBridgePatcherTest {
    private BaseLocationBridgePatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("base location bridge: advance methods", BaseLocationBridgePatcherTest::shape);
    }

    private static void shape() {
        byte[] original = readClass("com/fs/starfarer/campaign/BaseLocation");
        byte[] indexed = LocationIndexPatcher.patch(original);
        check(indexed != null, "base location index patch failed");
        byte[] patched = BaseLocationBridgePatcher.patch(indexed);
        check(patched != null && patched.length > 0, "bridge patch returned no class");
        ClassNode node = parse(patched);
        check(hasMethod(node, "perfAdvanceEvenIfPaused"), "missing perfAdvanceEvenIfPaused");
        check(hasMethod(node, "perfAdvance"), "missing perfAdvance");
    }

    private static boolean hasMethod(ClassNode node, String name) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && "(FLjava/lang/Object;)V".equals(method.desc)) {
                return true;
            }
        }
        return false;
    }

    private static ClassNode parse(byte[] bytes) {
        ClassNode node = new ClassNode();
        new org.objectweb.asm.ClassReader(bytes).accept(node, 0);
        return node;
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
