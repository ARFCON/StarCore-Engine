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
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import perf.galaxy.agent.CommodityOnMarketPatcher;

public final class CommodityOnMarketPatcherTest {
    private static final String OWNER = "com/fs/starfarer/campaign/econ/CommodityOnMarket";

    private CommodityOnMarketPatcherTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("commodity patch: reapplyEventMod shape", CommodityOnMarketPatcherTest::shape);
    }

    private static void shape() {
        byte[] original = readClass(OWNER);
        byte[] patched = CommodityOnMarketPatcher.patch(original);
        check(patched != null && patched.length > 0, "commodity patch returned no class");
        ClassNode node = new ClassNode();
        new ClassReader(patched).accept(node, 0);
        MethodNode method = findMethod(node, "reapplyEventMod", "()V");
        check(method != null, "reapplyEventMod missing after patch");
        int containsCalls = 0;
        int putFlags = 0;
        int gotos = 0;
        int hasEModCalls = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if ("java/util/HashMap".equals(call.owner) && "containsKey".equals(call.name)) {
                    containsCalls++;
                }
                if ("perf/galaxy/parallel/CommodityBatch".equals(call.owner) && "hasEMod".equals(call.name)) {
                    hasEModCalls++;
                }
            }
            if (insn instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) insn;
                if (field.getOpcode() == Opcodes.PUTFIELD && OWNER.equals(field.owner)
                        && "perfHasEMod".equals(field.name)) {
                    putFlags++;
                }
            }
            if (insn.getOpcode() == Opcodes.GOTO) {
                gotos++;
            }
        }
        check(containsCalls == 0, "expected no HashMap.containsKey left, got " + containsCalls);
        check(hasEModCalls == 1, "expected one hasEMod fast-path call, got " + hasEModCalls);
        check(putFlags == 3, "expected three perfHasEMod writes, got " + putFlags);
        check(gotos == 0, "expected eMod goto removed, got " + gotos);
        checkFlatModLookups(node);
    }

    private static void checkFlatModLookups(ClassNode node) {
        for (String name : new String[] {"getModValueForQuantity", "getQuantityForModValue"}) {
            MethodNode method = findMethod(node, name, "(F)F");
            check(method != null, name + " missing after patch");
            int helperCalls = 0;
            int mapGets = 0;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) {
                    continue;
                }
                MethodInsnNode call = (MethodInsnNode) insn;
                if ("perf/galaxy/parallel/CommodityBatch".equals(call.owner) && "getEMod".equals(call.name)) {
                    helperCalls++;
                }
                if ("java/util/HashMap".equals(call.owner) && "get".equals(call.name)) {
                    mapGets++;
                }
            }
            check(helperCalls == 2, name + " expected two getEMod helper calls, got " + helperCalls);
            check(mapGets == 0, name + " expected no HashMap.get left, got " + mapGets);
        }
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
