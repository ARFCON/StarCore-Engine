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
import perf.galaxy.agent.StarSystemIndexPatcher;
import perf.galaxy.agent.StarSystemSchedulePatcher;

public final class StarSystemSchedulePatcherTest {
    private StarSystemSchedulePatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("star schedule patch: CampaignEngine advance shape", StarSystemSchedulePatcherTest::shape);
    }

    private static void shape() {
        byte[] original = readClass("com/fs/starfarer/campaign/CampaignEngine");
        byte[] indexed = StarSystemIndexPatcher.patchCampaignEngine(original);
        check(indexed != null, "CampaignEngine index patch failed");
        byte[] patched = StarSystemSchedulePatcher.patch(indexed);
        check(patched != null && patched.length > 0, "star schedule patch returned no class");
        MethodNode method = findMethod(parse(patched), "advance", "(FLcom/fs/starfarer/util/A/new;)V");
        check(method != null, "CampaignEngine.advance missing after patch");
        check(hasCall(method, "perf/galaxy/schedule/StarSystemSchedule", "advance"),
                "star schedule helper call missing");
    }

    private static ClassNode parse(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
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
