package perf.galaxy.agent;

import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Renames the built-in label to AllCore Idle and replaces its value with all-core remaining CPU. */
public final class FpsDisplayPatcher {
    private static final String OWNER = "com/fs/graphics/util/A";
    private static final String OLD_LABEL = "FPS: %3d, Idle: %3d%%";
    private static final String NEW_LABEL = "FPS: %3d, AllCore Idle: %3d%%";
    private static final String HELPER = "perf/galaxy/perf/AllCoreLoad";

    private FpsDisplayPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        MethodNode method = findRenderMethod(node);
        if (method == null) {
            return null;
        }
        List<AbstractInsnNode[]> values = findIntegerValues(method);
        if (values.size() != 2) {
            return null;
        }
        if (!hasVanillaLabel(method)) {
            return null;
        }
        renameLabel(method);
        AbstractInsnNode[] idle = values.get(1);
        method.instructions.insertBefore(idle[0], new MethodInsnNode(Opcodes.INVOKESTATIC,
                HELPER, "remainingPercent", "()I", false));
        method.instructions.remove(idle[0]);
        method.instructions.remove(idle[1]);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean hasVanillaLabel(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof LdcInsnNode && OLD_LABEL.equals(((LdcInsnNode) insn).cst)) {
                return true;
            }
        }
        return false;
    }

    private static void renameLabel(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof LdcInsnNode && OLD_LABEL.equals(((LdcInsnNode) insn).cst)) {
                method.instructions.set(insn, new LdcInsnNode(NEW_LABEL));
                return;
            }
        }
    }

    private static MethodNode findRenderMethod(ClassNode node) {
        for (MethodNode method : node.methods) {
            if ("super".equals(method.name) && "(FF)V".equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static List<AbstractInsnNode[]> findIntegerValues(MethodNode method) {
        List<AbstractInsnNode> real = realInstructions(method);
        List<AbstractInsnNode[]> found = new ArrayList<AbstractInsnNode[]>();
        for (int index = 0; index + 2 < real.size(); index++) {
            AbstractInsnNode first = real.get(index);
            AbstractInsnNode second = real.get(index + 1);
            AbstractInsnNode third = real.get(index + 2);
            if (first.getOpcode() != Opcodes.ALOAD || !(first instanceof VarInsnNode)
                    || ((VarInsnNode) first).var != 0) {
                continue;
            }
            if (!(second instanceof FieldInsnNode) || second.getOpcode() != Opcodes.GETFIELD
                    || !OWNER.equals(((FieldInsnNode) second).owner)) {
                continue;
            }
            if (!(third instanceof MethodInsnNode) || third.getOpcode() != Opcodes.INVOKESTATIC
                    || !"java/lang/Integer".equals(((MethodInsnNode) third).owner)
                    || !"valueOf".equals(((MethodInsnNode) third).name)) {
                continue;
            }
            found.add(new AbstractInsnNode[]{first, second});
            index += 2;
        }
        return found;
    }

    private static List<AbstractInsnNode> realInstructions(MethodNode method) {
        List<AbstractInsnNode> real = new ArrayList<AbstractInsnNode>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
            if (insn.getOpcode() >= 0) {
                real.add(insn);
            }
        }
        return real;
    }
}
