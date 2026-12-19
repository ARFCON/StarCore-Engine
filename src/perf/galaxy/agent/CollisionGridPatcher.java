package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Replaces the uniform-grid collision query with a lazily built flat BVH (SSOptimizer MIT). */
public final class CollisionGridPatcher {
    private static final String OWNER = "com/fs/starfarer/combat/E/G";
    private static final String VECTOR = "org/lwjgl/util/vector/Vector2f";
    private static final String BVH = "perf/galaxy/combat/CollisionGridBvh";
    private static final String BRIDGE = "perf/galaxy/combat/CollisionGridBridge";
    private static final String FIELD = "perfGalaxyBvh";
    private static final String BVH_DESC = "Lperf/galaxy/combat/CollisionGridBvh;";

    private CollisionGridPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        MethodNode add = find(node, "addObject", "(Ljava/lang/Object;Lorg/lwjgl/util/vector/Vector2f;FF)V");
        MethodNode remove = find(node, "removeObject", "(Ljava/lang/Object;Lorg/lwjgl/util/vector/Vector2f;FF)V");
        MethodNode check = find(node, "getCheckIterator", "(Lorg/lwjgl/util/vector/Vector2f;FF)Ljava/util/Iterator;");
        if (add == null || remove == null || check == null || hasField(node)) {
            return null;
        }
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, FIELD, BVH_DESC, null, null));
        replace(add, ensure(), new InsnList());
        replace(remove, ensure(), new InsnList());
        replace(check, ensure(), new InsnList());
        addReference(add);
        addReference(remove);
        addReference(check);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void replace(MethodNode method, InsnList prefix, InsnList unused) {
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.instructions.add(prefix);
    }

    private static InsnList ensure() {
        InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, BVH_DESC));
        for (String[] field : new String[][] {
                { "o00000", "I" }, { "\u00f500000", "I" }, { "\u00d300000", "I" },
                { "float", "I" }, { "new", "F" } }) {
            code.add(new VarInsnNode(Opcodes.ALOAD, 0));
            code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, field[0], field[1]));
        }
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, BRIDGE, "ensure",
                "(" + BVH_DESC + "IIIIF)" + BVH_DESC, false));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, FIELD, BVH_DESC));
        return code;
    }

    private static void addReference(MethodNode method) {
        InsnList code = method.instructions;
        if (method.name.equals("getCheckIterator")) {
            code.add(new VarInsnNode(Opcodes.ALOAD, 0));
            code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, BVH_DESC));
            code.add(new VarInsnNode(Opcodes.ALOAD, 1));
            code.add(new FieldInsnNode(Opcodes.GETFIELD, VECTOR, "x", "F"));
            code.add(new VarInsnNode(Opcodes.ALOAD, 1));
            code.add(new FieldInsnNode(Opcodes.GETFIELD, VECTOR, "y", "F"));
            code.add(new VarInsnNode(Opcodes.FLOAD, 2));
            code.add(new VarInsnNode(Opcodes.FLOAD, 3));
            code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BVH, "getCheckIterator", "(FFFF)Ljava/util/Iterator;", false));
            code.add(new InsnNode(Opcodes.ARETURN));
            return;
        }
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, BVH_DESC));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, VECTOR, "x", "F"));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, VECTOR, "y", "F"));
        code.add(new VarInsnNode(Opcodes.FLOAD, 3));
        code.add(new VarInsnNode(Opcodes.FLOAD, 4));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BVH, method.name, "(Ljava/lang/Object;FFFF)V", false));
        code.add(new InsnNode(Opcodes.RETURN));
    }

    private static boolean hasField(ClassNode node) {
        for (FieldNode field : node.fields) {
            if (FIELD.equals(field.name)) {
                return true;
            }
        }
        return false;
    }

    private static MethodNode find(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
