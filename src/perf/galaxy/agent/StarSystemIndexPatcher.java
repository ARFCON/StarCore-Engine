package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;
import java.util.ArrayList;
import java.util.List;

/** Builds the CampaignEngine.getStarSystem cache patch and its invalidation hooks. */
public final class StarSystemIndexPatcher {
    private static final String CAMPAIGN_ENGINE = "com/fs/starfarer/campaign/CampaignEngine";
    private static final String STAR_SYSTEM = "com/fs/starfarer/campaign/StarSystem";
    private static final String STAR_SYSTEMS = "starSystems";
    private static final String LIST_DESC = "Ljava/util/List;";
    private static final String STAR_SYSTEM_API = "com/fs/starfarer/api/campaign/StarSystemAPI";
    private static final String GET_STAR_SYSTEM_DESC =
            "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/StarSystemAPI;";
    private static final String INDEX_OWNER = "perf/galaxy/index/StarSystemIndex";
    private static final String TAG_INDEX_OWNER = "perf/galaxy/index/TagIndex";
    private static final String ADVANCE_DESC = "(FLcom/fs/starfarer/util/A/new;)V";
    private static final String ENTITY_LOOKUP_OWNER = "perf/galaxy/index/EntityLookup";
    private static final String GET_ENTITY_BY_ID_DESC =
            "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/SectorEntityToken;";
    private static final String CONTAINS_HELPER_DESC =
            "(Lcom/fs/starfarer/api/campaign/LocationAPI;Ljava/lang/Object;)Z";

    private StarSystemIndexPatcher() {
    }

    public static byte[] patchCampaignEngine(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        boolean patched = patchGetStarSystem(node)
                && patchInvalidateHook(node, "createStarSystem",
                        "(Ljava/lang/String;)Lcom/fs/starfarer/api/campaign/StarSystemAPI;")
                && patchInvalidateHook(node, "removeStarSystem",
                        "(Lcom/fs/starfarer/api/campaign/StarSystemAPI;)V")
                && patchAdvanceFrameHook(node)
                && patchEntityLookupMembership(node);
        return patched ? write(node) : null;
    }

    private static boolean patchEntityLookupMembership(ClassNode node) {
        MethodNode method = findMethod(node, "getEntityById", GET_ENTITY_BY_ID_DESC);
        if (method == null) {
            return false;
        }
        List<AbstractInsnNode> real = new ArrayList<AbstractInsnNode>();
        for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null;
                insn = insn.getNext()) {
            if (insn.getOpcode() >= 0) {
                real.add(insn);
            }
        }
        int patched = 0;
        for (int i = 4; i < real.size(); i++) {
            AbstractInsnNode contains = real.get(i);
            if (!(contains instanceof MethodInsnNode)) {
                continue;
            }
            MethodInsnNode call = (MethodInsnNode) contains;
            if (!"java/util/List".equals(call.owner) || !"contains".equals(call.name)
                    || !"(Ljava/lang/Object;)Z".equals(call.desc)) {
                continue;
            }
            if (!matchesMembershipPrefix(real, i)) {
                return false;
            }
            method.instructions.set(contains, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    ENTITY_LOOKUP_OWNER, "containsInLocation", CONTAINS_HELPER_DESC, false));
            method.instructions.remove(real.get(i - 2));
            patched++;
        }
        return patched == 2;
    }

    private static boolean matchesMembershipPrefix(List<AbstractInsnNode> real, int containsIndex) {
        AbstractInsnNode entityArgument = real.get(containsIndex - 1);
        AbstractInsnNode getAllEntities = real.get(containsIndex - 2);
        AbstractInsnNode getLocation = real.get(containsIndex - 3);
        AbstractInsnNode receiver = real.get(containsIndex - 4);
        if (!(entityArgument instanceof VarInsnNode) || entityArgument.getOpcode() != Opcodes.ALOAD
                || ((VarInsnNode) entityArgument).var != 2) {
            return false;
        }
        if (!(receiver instanceof VarInsnNode) || receiver.getOpcode() != Opcodes.ALOAD
                || ((VarInsnNode) receiver).var != 2) {
            return false;
        }
        if (!(getLocation instanceof MethodInsnNode)
                || ((MethodInsnNode) getLocation).getOpcode() != Opcodes.INVOKEVIRTUAL
                || !"getContainingLocation".equals(((MethodInsnNode) getLocation).name)) {
            return false;
        }
        if (!(getAllEntities instanceof MethodInsnNode)) {
            return false;
        }
        MethodInsnNode getEntities = (MethodInsnNode) getAllEntities;
        return (getEntities.getOpcode() == Opcodes.INVOKEVIRTUAL
                || getEntities.getOpcode() == Opcodes.INVOKEINTERFACE)
                && "getAllEntities".equals(getEntities.name);
    }

    private static boolean patchAdvanceFrameHook(ClassNode node) {
        MethodNode method = findMethod(node, "advance", ADVANCE_DESC);
        if (method == null) {
            return false;
        }
        InsnList hook = new InsnList();
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TAG_INDEX_OWNER, "beginFrame", "()V", false));
        method.instructions.insert(hook);
        return true;
    }

    public static byte[] patchStarSystem(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        boolean patched = patchInvalidateHook(node, "setBaseName", "(Ljava/lang/String;)V")
                && patchInvalidateHook(node, "setOptionalUniqueId", "(Ljava/lang/String;)V");
        return patched ? write(node) : null;
    }

    private static boolean patchGetStarSystem(ClassNode node) {
        MethodNode method = findMethod(node, "getStarSystem", GET_STAR_SYSTEM_DESC);
        if (method == null || !usesStarSystemsField(method)) {
            return false;
        }
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        method.localVariables = null;
        method.visibleLocalVariableAnnotations = null;
        method.invisibleLocalVariableAnnotations = null;
        InsnList replacement = new InsnList();
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 0));
        replacement.add(new FieldInsnNode(Opcodes.GETFIELD, CAMPAIGN_ENGINE, STAR_SYSTEMS, LIST_DESC));
        replacement.add(new VarInsnNode(Opcodes.ALOAD, 1));
        replacement.add(new MethodInsnNode(Opcodes.INVOKESTATIC, INDEX_OWNER, "getStarSystem",
                "(Ljava/util/List;Ljava/lang/String;)L" + STAR_SYSTEM_API + ";", false));
        replacement.add(new InsnNode(Opcodes.ARETURN));
        method.instructions.add(replacement);
        return true;
    }

    private static boolean patchInvalidateHook(ClassNode node, String methodName, String desc) {
        MethodNode method = findMethod(node, methodName, desc);
        if (method == null) {
            return false;
        }
        InsnList hook = new InsnList();
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, INDEX_OWNER, "invalidate", "()V", false));
        method.instructions.insert(hook);
        return true;
    }

    private static boolean usesStarSystemsField(MethodNode method) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof FieldInsnNode) {
                FieldInsnNode field = (FieldInsnNode) insn;
                if (field.getOpcode() == Opcodes.GETFIELD
                        && CAMPAIGN_ENGINE.equals(field.owner)
                        && STAR_SYSTEMS.equals(field.name)
                        && LIST_DESC.equals(field.desc)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static MethodNode findMethod(ClassNode node, String name, String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }

    private static byte[] write(ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
