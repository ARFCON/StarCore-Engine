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
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Replaces Market.advance's commodity loop with the whitelist-parallel helper. */
public final class MarketCommodityPatcher {
    private static final String MARKET = "com/fs/starfarer/campaign/econ/Market";
    private static final String COMMODITY = "com/fs/starfarer/campaign/econ/CommodityOnMarket";
    private static final String STAT = "com/fs/starfarer/api/combat/MutableStatWithTempMods";
    private static final String HELPER = "perf/galaxy/parallel/CommodityBatch";
    private static final String ADVANCE_DESC = "(F)V";

    private MarketCommodityPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        MethodNode method = findMethod(node, "advance", ADVANCE_DESC);
        if (method == null || !method.tryCatchBlocks.isEmpty()) {
            return null;
        }
        List<AbstractInsnNode> real = realInstructions(method);
        int getIndex = findCall(real, MARKET, "getCommodities", "()Ljava/util/List;");
        int reapplyIndex = findCall(real, COMMODITY, "reapplyEventMod", "()V");
        if (getIndex < 0 || reapplyIndex <= getIndex) {
            return null;
        }
        int start = getIndex - 1;
        if (start < 0 || !isLoad(real.get(start), Opcodes.ALOAD, 0)) {
            return null;
        }
        Integer daysVar = validateStatLoop(real, getIndex, reapplyIndex);
        int end = findLoopEnd(real, reapplyIndex);
        if (daysVar == null || end < 0) {
            return null;
        }
        AbstractInsnNode startNode = real.get(start);
        AbstractInsnNode endNode = real.get(end);
        if (!jumpsStayInside(method, startNode, endNode, real)) {
            return null;
        }
        AbstractInsnNode after = endNode.getNext();
        if (after == null) {
            return null;
        }
        removeRange(method, startNode, endNode);
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new VarInsnNode(Opcodes.FLOAD, daysVar));
        replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "advanceCommodities",
                "(Lcom/fs/starfarer/campaign/econ/Market;F)V", false));
        method.instructions.insertBefore(after, replacement);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static Integer validateStatLoop(List<AbstractInsnNode> real, int getIndex, int reapplyIndex) {
        Integer daysVar = null;
        int statCalls = 0;
        for (int index = getIndex + 1; index < reapplyIndex; index++) {
            AbstractInsnNode insn = real.get(index);
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) insn;
            if (!STAT.equals(call.owner) || !"advance".equals(call.name) || !ADVANCE_DESC.equals(call.desc)) {
                continue;
            }
            statCalls++;
            AbstractInsnNode previous = index > 0 ? real.get(index - 1) : null;
            if (!(previous instanceof VarInsnNode) || previous.getOpcode() != Opcodes.FLOAD) {
                return null;
            }
            int current = ((VarInsnNode) previous).var;
            if (daysVar == null) {
                daysVar = current;
            } else if (daysVar != current) {
                return null;
            }
        }
        return statCalls == 4 ? daysVar : null;
    }

    private static int findLoopEnd(List<AbstractInsnNode> real, int reapplyIndex) {
        for (int index = reapplyIndex + 1; index + 1 < real.size() && index <= reapplyIndex + 5; index++) {
            AbstractInsnNode insn = real.get(index);
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) insn;
            if ("java/util/Iterator".equals(call.owner) && "hasNext".equals(call.name)
                    && "()Z".equals(call.desc) && real.get(index + 1) instanceof JumpInsnNode) {
                JumpInsnNode jump = (JumpInsnNode) real.get(index + 1);
                return jump.getOpcode() == Opcodes.IFNE ? index + 1 : -1;
            }
        }
        return -1;
    }

    private static boolean jumpsStayInside(MethodNode method, AbstractInsnNode start,
            AbstractInsnNode end, List<AbstractInsnNode> real) {
        int startIndex = real.indexOf(start);
        int endIndex = real.indexOf(end);
        Set<LabelNode> removedLabels = new HashSet<LabelNode>();
        for (AbstractInsnNode current = start; current != null; current = current.getNext()) {
            if (current instanceof LabelNode) {
                removedLabels.add((LabelNode) current);
            }
            if (current == end) {
                break;
            }
        }
        for (int index = 0; index < real.size(); index++) {
            if (index >= startIndex && index <= endIndex) {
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

    private static int findCall(List<AbstractInsnNode> real, String owner, String name, String desc) {
        int found = -1;
        for (int index = 0; index < real.size(); index++) {
            AbstractInsnNode insn = real.get(index);
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) insn;
            if (owner.equals(call.owner) && name.equals(call.name) && desc.equals(call.desc)) {
                if (found >= 0) {
                    return -1;
                }
                found = index;
            }
        }
        return found;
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
