package perf.galaxy.agent;

import java.util.ArrayList;
import java.util.List;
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
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Removes repeated eMod HashMap.containsKey lookups from CommodityOnMarket.reapplyEventMod. */
public final class CommodityOnMarketPatcher {
    private static final String OWNER = "com/fs/starfarer/campaign/econ/CommodityOnMarket";
    private static final String STAT = "com/fs/starfarer/api/combat/MutableStatWithTempMods";
    private static final String HAS_E_MOD = "perfHasEMod";
    private static final String E_MOD = "eMod";
    private static final String HELPER = "perf/galaxy/parallel/CommodityBatch";
    private static final String[] LOOKUP_METHODS = {"getModValueForQuantity", "getQuantityForModValue"};

    private CommodityOnMarketPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        MethodNode method = findMethod(node, "reapplyEventMod", "()V");
        if (method == null) {
            return null;
        }
        if (!hasBooleanField(node, HAS_E_MOD)) {
            node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT,
                    HAS_E_MOD, "Z", null, null));
        }
        List<AbstractInsnNode[]> patterns = findContainsPatterns(method);
        if (patterns.size() != 4) {
            return null;
        }
        MethodInsnNode modifyFlat = findModifyFlat(method);
        if (modifyFlat == null) {
            return null;
        }
        AbstractInsnNode afterModify = nextReal(modifyFlat);
        if (!(afterModify instanceof JumpInsnNode) || afterModify.getOpcode() != Opcodes.GOTO) {
            return null;
        }
        AbstractInsnNode initialPut = nextReal(patterns.get(0)[4]);
        if (!(initialPut instanceof FieldInsnNode) || initialPut.getOpcode() != Opcodes.PUTFIELD
                || !HAS_E_MOD.equals(((FieldInsnNode) initialPut).name)) {
            return null;
        }
        replaceInitialContains(method, patterns.get(0));
        AbstractInsnNode putfield = nextReal(patterns.get(3)[4]);
        if (!(putfield instanceof FieldInsnNode) || putfield.getOpcode() != Opcodes.PUTFIELD
                || !HAS_E_MOD.equals(((FieldInsnNode) putfield).name)) {
            return null;
        }
        for (int i = 1; i <= 2; i++) {
            replaceWithCachedFlag(method, patterns.get(i));
        }
        method.instructions.insert(modifyFlat, trueReturn());
        method.instructions.remove(afterModify);
        AbstractInsnNode previous = previousReal(patterns.get(3)[0]);
        if (previous == null || previous.getOpcode() != Opcodes.ALOAD) {
            return null;
        }
        replaceTail(method, previous, putfield);
        if (!patchFlatModLookups(node)) {
            return null;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean patchFlatModLookups(ClassNode node) {
        for (String name : LOOKUP_METHODS) {
            MethodNode method = findMethod(node, name, "(F)F");
            if (method == null || !replaceFlatModLookups(method)) {
                return false;
            }
        }
        return true;
    }

    private static boolean replaceFlatModLookups(MethodNode method) {
        List<AbstractInsnNode> real = realInstructions(method);
        int replaced = 0;
        for (int index = 0; index + 4 < real.size(); index++) {
            AbstractInsnNode[] pattern = flatModPattern(real, index);
            if (pattern == null) {
                continue;
            }
            InsnList replacement = new InsnList();
            replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
            replacement.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "available",
                    "Lcom/fs/starfarer/api/combat/MutableStatWithTempMods;"));
            replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "getEMod",
                    "(Lcom/fs/starfarer/api/combat/MutableStatWithTempMods;)Ljava/lang/Object;", false));
            method.instructions.insertBefore(pattern[0], replacement);
            for (AbstractInsnNode insn : pattern) {
                method.instructions.remove(insn);
            }
            replaced++;
            index += 4;
        }
        return replaced == 2;
    }

    private static AbstractInsnNode[] flatModPattern(List<AbstractInsnNode> real, int index) {
        AbstractInsnNode first = real.get(index);
        if (!(first instanceof VarInsnNode) || first.getOpcode() != Opcodes.ALOAD
                || ((VarInsnNode) first).var != 0) {
            return null;
        }
        AbstractInsnNode[] pattern = {first, real.get(index + 1), real.get(index + 2),
                real.get(index + 3), real.get(index + 4)};
        if (!(pattern[1] instanceof FieldInsnNode)) {
            return null;
        }
        FieldInsnNode field = (FieldInsnNode) pattern[1];
        if (field.getOpcode() != Opcodes.GETFIELD || !OWNER.equals(field.owner)
                || !"available".equals(field.name)) {
            return null;
        }
        if (!(pattern[2] instanceof MethodInsnNode)) {
            return null;
        }
        MethodInsnNode getFlatMods = (MethodInsnNode) pattern[2];
        if (getFlatMods.getOpcode() != Opcodes.INVOKEVIRTUAL || !STAT.equals(getFlatMods.owner)
                || !"getFlatMods".equals(getFlatMods.name)) {
            return null;
        }
        if (!(pattern[3] instanceof LdcInsnNode) || !E_MOD.equals(((LdcInsnNode) pattern[3]).cst)) {
            return null;
        }
        if (!(pattern[4] instanceof MethodInsnNode)) {
            return null;
        }
        MethodInsnNode get = (MethodInsnNode) pattern[4];
        if (get.getOpcode() != Opcodes.INVOKEVIRTUAL || !"java/util/HashMap".equals(get.owner)
                || !"get".equals(get.name)) {
            return null;
        }
        return pattern;
    }

    private static void replaceInitialContains(MethodNode method, AbstractInsnNode[] pattern) {
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "available",
                "Lcom/fs/starfarer/api/combat/MutableStatWithTempMods;"));
        replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "hasEMod",
                "(Lcom/fs/starfarer/api/combat/MutableStatWithTempMods;)Z", false));
        method.instructions.insertBefore(pattern[0], replacement);
        for (AbstractInsnNode insn : pattern) method.instructions.remove(insn);
    }

    private static void replaceWithCachedFlag(MethodNode method, AbstractInsnNode[] pattern) {
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, HAS_E_MOD, "Z"));
        method.instructions.insertBefore(pattern[0], replacement);
        for (AbstractInsnNode node : pattern) {
            method.instructions.remove(node);
        }
    }

    private static void replaceTail(MethodNode method, AbstractInsnNode start, AbstractInsnNode end) {
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new InsnNode(Opcodes.ICONST_0));
        replacement.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, HAS_E_MOD, "Z"));
        replacement.add(new InsnNode(Opcodes.RETURN));
        method.instructions.insertBefore(start, replacement);
        AbstractInsnNode current = start;
        while (current != null) {
            AbstractInsnNode next = current.getNext();
            boolean last = current == end;
            method.instructions.remove(current);
            if (last) {
                break;
            }
            current = next;
        }
    }

    private static InsnList trueReturn() {
        InsnList code = new InsnList();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new InsnNode(Opcodes.ICONST_1));
        code.add(new FieldInsnNode(Opcodes.PUTFIELD, OWNER, HAS_E_MOD, "Z"));
        code.add(new InsnNode(Opcodes.RETURN));
        return code;
    }

    private static List<AbstractInsnNode[]> findContainsPatterns(MethodNode method) {
        List<AbstractInsnNode> real = realInstructions(method);
        List<AbstractInsnNode[]> found = new ArrayList<AbstractInsnNode[]>();
        for (int i = 0; i + 4 < real.size(); i++) {
            if (matchesContainsPattern(real, i)) {
                found.add(new AbstractInsnNode[]{real.get(i), real.get(i + 1), real.get(i + 2),
                        real.get(i + 3), real.get(i + 4)});
            }
        }
        return found;
    }

    private static boolean matchesContainsPattern(List<AbstractInsnNode> real, int index) {
        AbstractInsnNode first = real.get(index);
        AbstractInsnNode second = real.get(index + 1);
        AbstractInsnNode third = real.get(index + 2);
        AbstractInsnNode fourth = real.get(index + 3);
        AbstractInsnNode fifth = real.get(index + 4);
        if (!(first instanceof VarInsnNode) || first.getOpcode() != Opcodes.ALOAD
                || ((VarInsnNode) first).var != 0) {
            return false;
        }
        if (!(second instanceof FieldInsnNode)) {
            return false;
        }
        FieldInsnNode field = (FieldInsnNode) second;
        if (field.getOpcode() != Opcodes.GETFIELD || !OWNER.equals(field.owner)
                || !"available".equals(field.name)) {
            return false;
        }
        if (!(third instanceof MethodInsnNode)) {
            return false;
        }
        MethodInsnNode getFlatMods = (MethodInsnNode) third;
        if (getFlatMods.getOpcode() != Opcodes.INVOKEVIRTUAL || !STAT.equals(getFlatMods.owner)
                || !"getFlatMods".equals(getFlatMods.name)) {
            return false;
        }
        if (!(fourth instanceof LdcInsnNode) || !E_MOD.equals(((LdcInsnNode) fourth).cst)) {
            return false;
        }
        if (!(fifth instanceof MethodInsnNode)) {
            return false;
        }
        MethodInsnNode containsKey = (MethodInsnNode) fifth;
        return containsKey.getOpcode() == Opcodes.INVOKEVIRTUAL
                && "java/util/HashMap".equals(containsKey.owner)
                && "containsKey".equals(containsKey.name);
    }

    private static MethodInsnNode findModifyFlat(MethodNode method) {
        MethodInsnNode found = null;
        for (AbstractInsnNode insn : realInstructions(method)) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.getOpcode() == Opcodes.INVOKEVIRTUAL && STAT.equals(call.owner)
                        && "modifyFlat".equals(call.name)
                        && "(Ljava/lang/String;FLjava/lang/String;)V".equals(call.desc)) {
                    if (found != null) {
                        return null;
                    }
                    found = call;
                }
            }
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

    private static AbstractInsnNode nextReal(AbstractInsnNode node) {
        AbstractInsnNode current = node.getNext();
        while (current != null && current.getOpcode() < 0) {
            current = current.getNext();
        }
        return current;
    }

    private static AbstractInsnNode previousReal(AbstractInsnNode node) {
        AbstractInsnNode current = node.getPrevious();
        while (current != null && current.getOpcode() < 0) {
            current = current.getPrevious();
        }
        return current;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static boolean hasBooleanField(ClassNode node, String name) {
        for (FieldNode field : node.fields) {
            if (name.equals(field.name) && "Z".equals(field.desc)) {
                return true;
            }
        }
        return false;
    }
}
