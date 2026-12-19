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

public final class StarSystemIndexPatcherTest {
    private static final String INDEX_OWNER = "perf/galaxy/index/StarSystemIndex";

    private StarSystemIndexPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("star system patch: CampaignEngine shape", StarSystemIndexPatcherTest::campaignEngineShape);
        runner.run("star system patch: StarSystem shape", StarSystemIndexPatcherTest::starSystemShape);
    }

    private static void campaignEngineShape() {
        byte[] original = readClass("campaign-engine",
                "com/fs/starfarer/campaign/CampaignEngine");
        byte[] patched = StarSystemIndexPatcher.patchCampaignEngine(original);
        check(patched != null && patched.length > 0, "CampaignEngine patch returned no class");
        ClassNode node = parse(patched);
        MethodNode get = findMethod(node, "getStarSystem",
                "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/StarSystemAPI;");
        MethodNode create = findMethod(node, "createStarSystem",
                "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/StarSystemAPI;");
        MethodNode remove = findMethod(node, "removeStarSystem",
                "(Lcom/fs/starfarer/api/campaign/StarSystemAPI;)V");
        MethodNode advance = findMethod(node, "advance", "(FLcom/fs/starfarer/util/A/new;)V");
        MethodNode lookup = findMethod(node, "getEntityById",
                "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/SectorEntityToken;");
        check(get != null && create != null && remove != null && advance != null,
                "expected CampaignEngine methods missing");
        check(hasCall(get, INDEX_OWNER, "getStarSystem"), "getStarSystem helper call missing");
        check(!hasCall(get, "java/lang/String", "toLowerCase"), "getStarSystem still scans strings");
        check(hasCall(create, INDEX_OWNER, "invalidate"), "createStarSystem invalidation hook missing");
        check(hasCall(remove, INDEX_OWNER, "invalidate"), "removeStarSystem invalidation hook missing");
        check(hasCall(advance, "perf/galaxy/index/TagIndex", "beginFrame"),
                "advance beginFrame hook missing");
        check(lookup != null && hasCall(lookup, "perf/galaxy/index/EntityLookup", "containsInLocation"),
                "getEntityById O(1) membership helper missing");
        check(!hasCall(lookup, "java/util/List", "contains"),
                "getEntityById still scans entity lists");
    }

    private static void starSystemShape() {
        byte[] original = readClass("star-system", "com/fs/starfarer/campaign/StarSystem");
        byte[] patched = StarSystemIndexPatcher.patchStarSystem(original);
        check(patched != null && patched.length > 0, "StarSystem patch returned no class");
        ClassNode node = parse(patched);
        MethodNode setBaseName = findMethod(node, "setBaseName", "(Ljava/lang/String;)V");
        MethodNode setUniqueId = findMethod(node, "setOptionalUniqueId", "(Ljava/lang/String;)V");
        check(setBaseName != null && setUniqueId != null, "expected StarSystem setters missing");
        check(hasCall(setBaseName, INDEX_OWNER, "invalidate"), "setBaseName invalidation hook missing");
        check(hasCall(setUniqueId, INDEX_OWNER, "invalidate"), "setOptionalUniqueId invalidation hook missing");
    }

    private static ClassNode parse(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        return node;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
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

    private static byte[] readClass(String label, String internalName) {
        String core = System.getProperty("starsector.core", "D:\\y\\E\\c\\Starsector\\starsector-core");
        Path jarPath = Paths.get(core, "starfarer_obf.jar");
        try (ZipFile zip = new ZipFile(jarPath.toFile())) {
            ZipEntry entry = Objects.requireNonNull(zip.getEntry(internalName + ".class"),
                    "missing class entry: " + internalName);
            try (InputStream input = zip.getInputStream(entry)) {
                return input.readAllBytes();
            }
        } catch (IOException failure) {
            throw new IllegalStateException("cannot read " + label, failure);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
