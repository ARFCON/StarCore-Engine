package perf.galaxy.agent;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Replaces CampaignEngine.advance's normal-path star-system scan with StarSystemSchedule. */
public final class StarSystemSchedulePatcher {
    private static final String ENGINE = "com/fs/starfarer/campaign/CampaignEngine";
    private static final String BASE_LOCATION = "com/fs/starfarer/campaign/BaseLocation";
    private static final String SCHEDULE = "perf/galaxy/schedule/StarSystemSchedule";
    private static final String ADVANCE_DESC = "(FLcom/fs/starfarer/util/A/new;)V";

    private StarSystemSchedulePatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        MethodNode method = findMethod(node, "advance", ADVANCE_DESC);
        if (method == null || !method.tryCatchBlocks.isEmpty()) {
            return null;
        }
        List<AbstractInsnNode> real = realInstructions(method);
        int[] loop = findNormalLoop(real);
        if (loop == null) {
            return null;
        }
        AbstractInsnNode startNode = real.get(loop[0]);
        AbstractInsnNode endNode = real.get(loop[1]);
        if (!jumpsStayInside(real, loop[0], loop[1])) {
            return null;
        }
        AbstractInsnNode after = endNode.getNext();
        if (after == null) {
            return null;
        }
        removeRange(method, startNode, endNode);
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new VarInsnNode(Opcodes.FLOAD, 1));
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 2));
        replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SCHEDULE, "advance",
                "(Lcom/fs/starfarer/campaign/CampaignEngine;FLjava/lang/Object;)V", false));
        method.instructions.insertBefore(after, replacement);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static int[] findNormalLoop(List<AbstractInsnNode> real) {
        int[] result = null;
        for (int index = 1; index + 3 < real.size(); index++) {
            AbstractInsnNode insn = real.get(index);
            if (!(insn instanceof FieldInsnNode) || insn.getOpcode() != Opcodes.GETFIELD) {
                continue;
            }
            FieldInsnNode field = (FieldInsnNode) insn;
            if (!ENGINE.equals(field.owner) || !"starSystems".equals(field.name)
                    || !"Ljava/util/List;".equals(field.desc)) {
                continue;
            }
            if (!isLoad(real.get(index - 1), Opcodes.ALOAD, 0)) {
                continue;
            }
            AbstractInsnNode iteratorCall = real.get(index + 1);
            if (!(iteratorCall instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) iteratorCall;
            if (!"java/util/List".equals(call.owner) || !"iterator".equals(call.name)
                    || !"()Ljava/util/Iterator;".equals(call.desc)) {
                continue;
            }
            AbstractInsnNode store = real.get(index + 2);
            if (!(store instanceof VarInsnNode) || store.getOpcode() != Opcodes.ASTORE) {
                continue;
            }
            int iteratorVar = ((VarInsnNode) store).var;
            int end = findLoopEnd(real, index + 3, iteratorVar);
            if (end < 0 || !containsDeactivate(real, index - 1, end)) {
                continue;
            }
            if (result != null) {
                return null;
            }
            result = new int[] {index - 1, end};
        }
        return result;
    }

    private static int findLoopEnd(List<AbstractInsnNode> real, int from, int iteratorVar) {
        for (int index = from; index + 2 < real.size(); index++) {
            if (!isLoad(real.get(index), Opcodes.ALOAD, iteratorVar)) {
                continue;
            }
            AbstractInsnNode next = real.get(index + 1);
            if (next instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) next;
                if ("java/util/Iterator".equals(call.owner) && "hasNext".equals(call.name)
                        && "()Z".equals(call.desc) && real.get(index + 2) instanceof JumpInsnNode) {
                    JumpInsnNode jump = (JumpInsnNode) real.get(index + 2);
                    if (jump.getOpcode() == Opcodes.IFNE) {
                        return index + 2;
                    }
                }
            }
        }
        return -1;
    }

    private static boolean containsDeactivate(List<AbstractInsnNode> real, int start, int end) {
        for (int index = start; index <= end; index++) {
            AbstractInsnNode insn = real.get(index);
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) insn;
            if (BASE_LOCATION.equals(call.owner) && "setActiveThisFrame".equals(call.name)
                    && "(Z)V".equals(call.desc) && index > 0) {
                AbstractInsnNode previous = real.get(index - 1);
                if (previous instanceof InsnNode && previous.getOpcode() == Opcodes.ICONST_0) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean jumpsStayInside(List<AbstractInsnNode> real, int start, int end) {
        Set<LabelNode> removedLabels = new HashSet<LabelNode>();
        for (int index = start; index <= end; index++) {
            AbstractInsnNode insn = real.get(index);
            if (insn instanceof LabelNode) {
                removedLabels.add((LabelNode) insn);
            }
        }
        for (int index = 0; index < real.size(); index++) {
            if (index >= start && index <= end) {
                continue;
            }
            AbstractInsnNode insn = real.get(index);
            if (insn instanceof JumpInsnNode && removedLabels.contains(((JumpInsnNode) insn).label)) {
                return false;
            }
        }
        return true;
    }

    private static void removeRange(MethodNode method, AbstractInsnNode start, AbstractInsnNode end) {
        AbstractInsnNode current = start;
        while (true) {
            AbstractInsnNode next = current.getNext();
            method.instructions.remove(current);
            if (current == end) {
                return;
            }
            current = next;
        }
    }

    private static boolean isLoad(AbstractInsnNode insn, int opcode, int var) {
        return insn instanceof VarInsnNode && insn.getOpcode() == opcode && ((VarInsnNode) insn).var == var;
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

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
