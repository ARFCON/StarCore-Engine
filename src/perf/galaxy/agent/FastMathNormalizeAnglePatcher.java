package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Replaces prototype.Utils.normalizeAngle with FastMath.normalizeAngle (SSOptimizer MIT). */
public final class FastMathNormalizeAnglePatcher {
    private static final String OWNER = "com/fs/starfarer/prototype/Utils";
    private static final String METHOD = "o00000";
    private static final String DESC = "(F)F";
    private static final String FAST = "perf/galaxy/math/FastMath";

    private FastMathNormalizeAnglePatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassReader reader = new ClassReader(classfileBuffer);
        if (!OWNER.equals(reader.getClassName())) return null;
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        MethodNode target = null;
        for (MethodNode method : node.methods) {
            if (METHOD.equals(method.name) && DESC.equals(method.desc)) {
                target = method;
                break;
            }
        }
        if (target == null || (target.access & Opcodes.ACC_STATIC) == 0) return null;
        target.instructions.clear();
        target.tryCatchBlocks.clear();
        target.localVariables = null;
        InsnList code = target.instructions;
        code.add(new VarInsnNode(Opcodes.FLOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, FAST, "normalizeAngle", DESC, false));
        code.add(new InsnNode(Opcodes.FRETURN));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
