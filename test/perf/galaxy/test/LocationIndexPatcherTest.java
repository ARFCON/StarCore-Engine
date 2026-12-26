package perf.galaxy.test;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import java.io.IOException;
import java.io.InputStream;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Objects;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.LocationIndexPatcher;
import perf.galaxy.index.EntityLookup;
import perf.galaxy.index.LocationEntityMap;

public final class LocationIndexPatcherTest {
    private static final String BASE_LOCATION = "com.fs.starfarer.campaign.BaseLocation";
    private static final String ADVANCE_DESC = "(FLcom/fs/starfarer/util/A/new;)V";
    private static final String GET_BY_ID_DESC =
            "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/SectorEntityToken;";
    private static final String GET_ENTITIES_WITH_TAG_DESC =
            "(Ljava/lang/String;)Ljava/util/List;";

    private LocationIndexPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("index patch: BaseLocation shape", LocationIndexPatcherTest::patchShape);
        runner.run("index map: basic operations", LocationIndexPatcherTest::mapBasics);
        runner.run("index map: add and lookup hooks", LocationIndexPatcherTest::hookLookup);
        runner.run("index map: duplicate degradation", LocationIndexPatcherTest::duplicateDegrades);
        runner.run("index map: null id", LocationIndexPatcherTest::nullId);
    }

    private static void patchShape() {
        byte[] original = readClass("com/fs/starfarer/campaign/BaseLocation");
        byte[] patched = LocationIndexPatcher.patch(original);
        check(patched != null && patched.length > 0, "index patch returned no class");
        ClassNode node = parse(patched);
        MethodNode lookup = findMethod(node, "getEntityById", GET_BY_ID_DESC);
        MethodNode rebuild = findMethod(node, "rebuildIDToEntityMap", "()V");
        MethodNode add = findMethod(node, "addObjectReal", "(Ljava/lang/Object;)V");
        MethodNode remove = findMethod(node, "removeObjectReal", "(Ljava/lang/Object;)V");
        MethodNode advance = findMethod(node, "advance", ADVANCE_DESC);
        MethodNode tagQuery = findMethod(node, "getEntitiesWithTag", GET_ENTITIES_WITH_TAG_DESC);
        check(lookup != null && rebuild != null && add != null && remove != null && advance != null
                && tagQuery != null,
                "expected BaseLocation methods missing after patch");
        check(hasCall(lookup, "perf/galaxy/index/EntityLookup", "getEntityById"), "lookup helper missing");
        check(!hasCall(lookup, "java/lang/String", "toLowerCase"), "lookup still calls toLowerCase");
        check(hasCall(rebuild, "perf/galaxy/index/EntityLookup", "buildIndex"), "buildIndex helper missing");
        check(hasCall(tagQuery, "perf/galaxy/index/TagIndex", "getEntitiesWithTag"),
                "tag query helper missing");
        check(!hasCall(rebuild, "java/lang/String", "toLowerCase"), "rebuild still scans ids");
        check(hasCall(add, "perf/galaxy/index/EntityLookup", "onAdd"), "add hook missing");
        check(hasCall(remove, "perf/galaxy/index/EntityLookup", "onRemove"), "remove hook missing");
        check((add.access & Opcodes.ACC_SYNCHRONIZED) != 0, "addObjectReal must synchronize on BaseLocation");
        check((remove.access & Opcodes.ACC_SYNCHRONIZED) != 0, "removeObjectReal must synchronize on BaseLocation");
        check(!hasIdMapClear(advance), "advance still clears idToEntity");
    }

    private static void mapBasics() {
        LocationEntityMap map = new LocationEntityMap(4);
        SectorEntityToken alpha = entity("Alpha");
        SectorEntityToken beta = entity("Beta");
        map.put("Alpha", alpha);
        map.put("Beta", beta);
        check(map.get("Alpha") == alpha, "exact lookup");
        check(map.findFold("ALPHA") == alpha, "folded lookup");
        check(map.containsEntity(alpha), "member check");
        check(map.isHealthy(), "unique map must be healthy");
        check(map.removeEntity(alpha), "remove member");
        check(map.get("Alpha") == null, "exact entry removed");
        check(map.findFold("alpha") == null, "folded entry removed");
        check(!map.containsEntity(alpha), "member removed");
        check(!map.removeEntity(alpha), "second remove must be false");
    }

    private static void hookLookup() {
        LocationEntityMap map = new LocationEntityMap(4);
        SectorEntityToken alpha = entity("Alpha");
        EntityLookup.onAdd(null, map, alpha);
        check(EntityLookup.getEntityById(null, map, "Alpha") == alpha, "exact id lookup");
        check(EntityLookup.getEntityById(null, map, "ALPHA") == alpha, "folded id lookup");
        check(EntityLookup.getEntityById(null, map, "missing") == null, "missing id lookup");
        EntityLookup.onRemove(null, map, alpha);
        check(EntityLookup.getEntityById(null, map, "Alpha") == null, "removed id lookup");
    }

    private static void duplicateDegrades() {
        LocationEntityMap map = new LocationEntityMap(4);
        map.put("Alpha", entity("Alpha"));
        map.put("alpha", entity("lower"));
        check(!map.isHealthy(), "folded collision must mark map degraded");
    }

    private static void nullId() {
        LocationEntityMap map = new LocationEntityMap(2);
        SectorEntityToken entity = entity(null);
        map.put(null, entity);
        check(map.get(null) == entity, "null exact key lookup");
        check(map.containsEntity(entity), "null-id member tracked");
        check(map.removeEntity(entity), "null-id member removed");
        check(map.get(null) == null, "null exact key removed");
    }

    private static SectorEntityToken entity(String id) {
        return (SectorEntityToken) Proxy.newProxyInstance(
                SectorEntityToken.class.getClassLoader(),
                new Class<?>[]{SectorEntityToken.class},
                (proxy, method, args) -> {
                    if ("getId".equals(method.getName())) {
                        return id;
                    }
                    if ("toString".equals(method.getName())) {
                        return "Entity(" + id + ")";
                    }
                    if ("hashCode".equals(method.getName())) {
                        return System.identityHashCode(proxy);
                    }
                    if ("equals".equals(method.getName())) {
                        return proxy == args[0];
                    }
                    return null;
                });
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

    private static boolean hasIdMapClear(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) insn;
                if (field.getOpcode() == Opcodes.PUTFIELD
                        && "com/fs/starfarer/campaign/BaseLocation".equals(field.owner)
                        && "idToEntity".equals(field.name)) {
                    return true;
                }
            }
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
}
