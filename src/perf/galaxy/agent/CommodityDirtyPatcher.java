package perf.galaxy.agent;

import java.util.List;
import java.util.ArrayList;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Skips reapplyEventMod when combined trade quantity and available stat are unchanged. */
public final class CommodityDirtyPatcher {
    private static final String OWNER = "com/fs/starfarer/campaign/econ/CommodityOnMarket";
    private static final String STAT = "com/fs/starfarer/api/combat/MutableStatWithTempMods";
    private static final String VALID = "perfCacheValid";
    private static final String QTY = "perfCacheQty";
    private static final String AVAILABLE = "perfCacheAvailable";

    private CommodityDirtyPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        MethodNode method = findMethod(node, "reapplyEventMod", "()V");
        if (method == null || !method.tryCatchBlocks.isEmpty()) {
            return null;
        }
        List<AbstractInsnNode> real = realInstructions(method);
        MethodInsnNode combined = findCombined(real);
        if (combined == null) {
            return null;
        }
        AbstractInsnNode afterCombined = nextReal(combined);
        if (!(afterCombined instanceof VarInsnNode) || afterCombined.getOpcode() != Opcodes.FSTORE) {
            return null;
        }
        int qtyVar = ((VarInsnNode) afterCombined).var;
        AbstractInsnNode lastReturn = lastReturn(real);
        if (lastReturn == null) {
            return null;
        }
        addField(node, VALID, "Z");
        addField(node, QTY, "F");
        addField(node, AVAILABLE, "F");
        InsnList guard = guard(qtyVar);
        AbstractInsnNode afterStore = nextReal(afterCombined);
        if (afterStore == null) {
            return null;
        }
        method.instructions.insertBefore(afterStore, guard);
        method.instructions.insertBefore(lastReturn, cacheUpdate(qtyVar));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static InsnList guard(int qtyVar) {
        LabelNode miss = new LabelNode();
        InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, VALID, "Z"));
        code.add(new JumpInsnNode(Opcodes.IFEQ, miss));
        code.add(new VarInsnNode(Opcodes.FLOAD, qtyVar));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, QTY, "F"));
        code.add(new InsnNode(Opcodes.FCMPL));
        code.add(new JumpInsnNode(Opcodes.IFNE, miss));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "available",
                "Lcom/fs/starfarer/api/combat/MutableStatWithTempMods;"));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, STAT, "getModifiedValue", "()F", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, AVAILABLE, "F"));
        code.add(new InsnNode(Opcodes.FCMPL));
        code.add(new JumpInsnNode(Opcodes.IFNE, miss));
        code.add(new InsnNode(Opcodes.RETURN));
        code.add(miss);
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new InsnNode(Opcodes.ICONST_0));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, VALID, "Z"));
        return code;
    }

    private static InsnList cacheUpdate(int qtyVar) {
        InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, qtyVar));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, QTY, "F"));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "available",
                "Lcom/fs/starfarer/api/combat/MutableStatWithTempMods;"));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, STAT, "getModifiedValue", "()F", false));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, AVAILABLE, "F"));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new InsnNode(Opcodes.ICONST_1));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, VALID, "Z"));
        return code;
    }

    private static void addField(ClassNode node, String name, String desc) {
        for (FieldNode field : node.fields) {
            if (name.equals(field.name) && desc.equals(field.desc)) {
                return;
            }
        }
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT, name, desc, null, null));
    }

    private static MethodInsnNode findCombined(List<AbstractInsnNode> real) {
        MethodInsnNode found = null;
        for (AbstractInsnNode insn : real) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (OWNER.equals(call.owner) && "getCombinedTradeModQuantity".equals(call.name)
                        && "()F".equals(call.desc)) {
                    if (found != null) {
                        return null;
                    }
                    found = call;
                }
            }
        }
        return found;
    }

    private static AbstractInsnNode lastReturn(List<AbstractInsnNode> real) {
        for (int index = real.size() - 1; index >= 0; index--) {
            AbstractInsnNode insn = real.get(index);
            if (insn.getOpcode() == Opcodes.RETURN) {
                return insn;
            }
        }
        return null;
    }

    private static AbstractInsnNode nextReal(AbstractInsnNode node) {
        AbstractInsnNode current = node.getNext();
        while (current != null && current.getOpcode() < 0) {
            current = current.getNext();
        }
        return current;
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
