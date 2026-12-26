package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Builds the BaseLocation index patch. No game jar is modified on disk. */
public final class LocationIndexPatcher {
    private static final String BASE_LOCATION = "com/fs/starfarer/campaign/BaseLocation";
    private static final String ID_MAP = "idToEntity";
    private static final String MAP_DESC = "Ljava/util/Map;";
    private static final String ADVANCE_DESC = "(FLcom/fs/starfarer/util/A/new;)V";
    private static final String GET_BY_ID_DESC =
            "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/SectorEntityToken;";
    private static final String REBUILD_DESC = "()V";
    private static final String OBJECT_DESC = "(Ljava/lang/Object;)V";
    private static final String ENTITY_LOOKUP = "perf/galaxy/index/EntityLookup";
    private static final String GET_BY_ID_HELPER_DESC =
            "(L" + BASE_LOCATION + ";Ljava/util/Map;Ljava/lang/String;)"
                    + "Lcom/fs/starfarer/api/campaign/SectorEntityToken;";
    private static final String GET_ENTITIES_WITH_TAG_DESC =
            "(Ljava/lang/String;)Ljava/util/List;";
    private static final String TAG_INDEX = "perf/galaxy/index/TagIndex";

    private LocationIndexPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        boolean patched = patchAdvance(node)
                && patchGetEntityById(node)
                && patchRebuild(node)
                && patchTagQuery(node)
                && patchObjectHook(node, "addObjectReal", "add", "onAdd")
                && patchObjectHook(node, "removeObjectReal", "remove", "onRemove");
        if (!patched) {
            return null;
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static boolean patchAdvance(ClassNode node) {
        MethodNode method = findMethod(node, "advance", ADVANCE_DESC);
        if (method == null) {
            return false;
        }
        FieldInsnNode field = null;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (isIdMapField(insn, Opcodes.PUTFIELD)) {
                field = (FieldInsnNode) insn;
                break;
            }
        }
        if (field == null) {
            return false;
        }
        AbstractInsnNode previous = previousReal(field);
        if (previous == null || previous.getOpcode() != Opcodes.ACONST_NULL) {
            return false;
        }
        AbstractInsnNode receiver = previousReal(previous);
        if (receiver == null || receiver.getOpcode() != Opcodes.ALOAD
                || ((VarInsnNode) receiver).var != 0) {
            return false;
        }
        method.instructions.remove(field);
        method.instructions.remove(previous);
        method.instructions.remove(receiver);
        return true;
    }

    private static boolean patchGetEntityById(ClassNode node) {
        MethodNode method = findMethod(node, "getEntityById", GET_BY_ID_DESC);
        if (method == null) {
            return false;
        }
        boolean sawField = false;
        boolean sawRebuild = false;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (isIdMapField(insn, Opcodes.GETFIELD)) {
                sawField = true;
            }
            if (isRebuildCall(insn)) {
                sawRebuild = true;
            }
        }
        if (!sawField || !sawRebuild) {
            return false;
        }
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.visibleLocalVariableAnnotations = null;
        method.invisibleLocalVariableAnnotations = null;
        method.instructions.add(fastLookupMethod());
        return true;
    }

    private static boolean patchRebuild(ClassNode node) {
        MethodNode method = findMethod(node, "rebuildIDToEntityMap", REBUILD_DESC);
        if (method == null) {
            return false;
        }
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.visibleLocalVariableAnnotations = null;
        method.invisibleLocalVariableAnnotations = null;
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, ENTITY_LOOKUP, "buildIndex",
                "(L" + BASE_LOCATION + ";)Lperf/galaxy/index/LocationEntityMap;", false));
        replacement.add(new FieldInsnNode(Opcodes.PUTFIELD, BASE_LOCATION, ID_MAP, MAP_DESC));
        replacement.add(new InsnNode(Opcodes.RETURN));
        method.instructions.add(replacement);
        return true;
    }

    private static boolean patchObjectHook(ClassNode node, String methodName, String operation, String hook) {
        MethodNode method = findMethod(node, methodName, OBJECT_DESC);
        if (method == null) {
            return false;
        }
        MethodInsnNode target = null;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                        && "com/fs/util/container/repo/ObjectRepository".equals(call.owner)
                        && operation.equals(call.name)) {
                    target = call;
                    break;
                }
            }
        }
        if (target == null) {
            return false;
        }
        AbstractInsnNode pop = nextReal(target);
        if (pop == null || pop.getOpcode() != Opcodes.POP) {
            return false;
        }
        InsnList hookCode = new InsnList();
        hookCode.add(new VarInsnNode(Opcodes.ALOAD, 0));
        hookCode.add(new VarInsnNode(Opcodes.ALOAD, 0));
        hookCode.add(new FieldInsnNode(Opcodes.GETFIELD, BASE_LOCATION, ID_MAP, MAP_DESC));
        hookCode.add(new VarInsnNode(Opcodes.ALOAD, 1));
        hookCode.add(new MethodInsnNode(Opcodes.INVOKESTATIC, ENTITY_LOOKUP, hook,
                "(L" + BASE_LOCATION + ";Ljava/util/Map;Ljava/lang/Object;)V", false));
        method.instructions.insert(pop, hookCode);
        // EntityLookup snapshots synchronize on the BaseLocation; writers must share that monitor.
        method.access |= Opcodes.ACC_SYNCHRONIZED;
        return true;
    }

    private static InsnList fastLookupMethod() {
        InsnList code = new InsnList();
        LabelNode ready = new LabelNode();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, BASE_LOCATION, ID_MAP, MAP_DESC));
        code.add(new JumpInsnNode(Opcodes.IFNONNULL, ready));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BASE_LOCATION, "rebuildIDToEntityMap",
                REBUILD_DESC, false));
        code.add(ready);
        code.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, BASE_LOCATION, ID_MAP, MAP_DESC));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, ENTITY_LOOKUP, "getEntityById",
                GET_BY_ID_HELPER_DESC, false));
        code.add(new InsnNode(Opcodes.ARETURN));
        return code;
    }

    private static boolean isRebuildCall(AbstractInsnNode insn) {
        if (!(insn instanceof MethodInsnNode)) {
            return false;
        }
        MethodInsnNode call = (MethodInsnNode) insn;
        return call.getOpcode() == Opcodes.INVOKEVIRTUAL
                && BASE_LOCATION.equals(call.owner)
                && "rebuildIDToEntityMap".equals(call.name)
                && REBUILD_DESC.equals(call.desc);
    }

    private static boolean patchTagQuery(ClassNode node) {
        MethodNode method = findMethod(node, "getEntitiesWithTag", GET_ENTITIES_WITH_TAG_DESC);
        if (method == null || !usesHasTag(method)) {
            return false;
        }
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.visibleLocalVariableAnnotations = null;
        method.invisibleLocalVariableAnnotations = null;
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 1));
        replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TAG_INDEX, "getEntitiesWithTag",
                "(L" + BASE_LOCATION + ";Ljava/lang/String;)Ljava/util/List;", false));
        replacement.add(new InsnNode(Opcodes.ARETURN));
        method.instructions.add(replacement);
        return true;
    }

    private static boolean usesHasTag(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if ("com/fs/starfarer/api/campaign/SectorEntityToken".equals(call.owner)
                        && "hasTag".equals(call.name)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isIdMapField(AbstractInsnNode insn, int opcode) {
        if (!(insn instanceof FieldInsnNode)) {
            return false;
        }
        FieldInsnNode field = (FieldInsnNode) insn;
        return field.getOpcode() == opcode
                && BASE_LOCATION.equals(field.owner)
                && ID_MAP.equals(field.name)
                && MAP_DESC.equals(field.desc);
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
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

    private static AbstractInsnNode previousReal(AbstractInsnNode node) {
        AbstractInsnNode current = node.getPrevious();
        while (current != null && current.getOpcode() < 0) {
            current = current.getPrevious();
        }
        return current;
    }
}
