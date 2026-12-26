package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Defensive locks for shared vanilla state touched by parallel campaign batches:
 * FleetData members/sync, BuffManager buff lists, RouteManager route lists, plus a null guard
 * for FleetData's member comparator. Parallel partition locks remain the primary protection;
 * these are cheap session-wide backstops for cross-fleet/cross-market accesses.
 */
public final class ParallelGuardTransformer implements ClassFileTransformer {
    private static final String FLEET_DATA = "com/fs/starfarer/campaign/fleet/FleetData";
    private static final String FLEET_DATA_COMPARATOR = "com/fs/starfarer/campaign/fleet/FleetData$1";
    private static final String BUFF_MANAGER = "com/fs/starfarer/campaign/BuffManager";
    private static final String ROUTE_MANAGER = "com/fs/starfarer/api/impl/campaign/fleets/RouteManager";
    private static final String COMPARATOR_DESC =
            "(Lcom/fs/starfarer/campaign/fleet/FleetMember;Lcom/fs/starfarer/campaign/fleet/FleetMember;)I";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        try {
            if (FLEET_DATA.equals(className)) return patchFleetData(bytes);
            if (FLEET_DATA_COMPARATOR.equals(className)) return patchFleetDataComparator(bytes);
            if (BUFF_MANAGER.equals(className)) return patchBuffManager(bytes);
            if (ROUTE_MANAGER.equals(className)) return patchRouteManager(bytes);
        } catch (Throwable failure) {
            GalaxyAgent.log("parallel guard patch failed: " + className + ": " + failure);
        }
        return null;
    }

    public static byte[] patchFleetData(final byte[] bytes) {
        return patchSynchronizedClass(bytes, FLEET_DATA);
    }

    public static byte[] patchBuffManager(final byte[] bytes) {
        return patchSynchronizedClass(bytes, BUFF_MANAGER);
    }

    public static byte[] patchRouteManager(final byte[] bytes) {
        return patchSynchronizedClass(bytes, ROUTE_MANAGER);
    }

    /** Makes every instance method of a vanilla shared-state class mutually exclusive on its monitor. */
    static byte[] patchSynchronizedClass(final byte[] bytes, final String expectedName) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!expectedName.equals(node.name)) return null;
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (!isSynchronizable(method)) continue;
            method.access |= Opcodes.ACC_SYNCHRONIZED;
            changed = true;
        }
        if (!changed) return null;
        ClassWriter writer = new ClassWriter(0);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean isSynchronizable(final MethodNode method) {
        if (method.name.startsWith("<")) return false;
        int skip = Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE
                | Opcodes.ACC_SYNCHRONIZED;
        return (method.access & skip) == 0;
    }

    /** Null-guards FleetData$1.super: concurrent member removal must never NPE the sorter. */
    public static byte[] patchFleetDataComparator(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!FLEET_DATA_COMPARATOR.equals(node.name)) return null;
        MethodNode method = findMethod(node, "super", COMPARATOR_DESC);
        if (method == null || hasNullGuard(method)) return null;
        LabelNode nullReturn = new LabelNode();
        InsnList pre = new InsnList();
        pre.add(new VarInsnNode(Opcodes.ALOAD, 1));
        pre.add(new JumpInsnNode(Opcodes.IFNULL, nullReturn));
        pre.add(new VarInsnNode(Opcodes.ALOAD, 2));
        pre.add(new JumpInsnNode(Opcodes.IFNULL, nullReturn));
        method.instructions.insert(pre);
        method.instructions.add(nullReturn);
        method.instructions.add(new InsnNode(Opcodes.ICONST_0));
        method.instructions.add(new InsnNode(Opcodes.IRETURN));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(final String a, final String b) {
                return "java/lang/Object";
            }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean hasNullGuard(final MethodNode method) {
        AbstractInsnNode first = nextReal(method.instructions.getFirst());
        if (first == null || first.getOpcode() != Opcodes.ALOAD) return false;
        AbstractInsnNode second = nextReal(first.getNext());
        return second != null && second.getOpcode() == Opcodes.IFNULL;
    }

    private static AbstractInsnNode nextReal(final AbstractInsnNode node) {
        AbstractInsnNode current = node;
        while (current != null && current.getOpcode() < 0) current = current.getNext();
        return current;
    }

    private static MethodNode findMethod(final ClassNode node, final String name, final String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) return method;
        }
        return null;
    }
}
