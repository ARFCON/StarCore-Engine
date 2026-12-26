package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FrameNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Installs CampaignFleet.updateCounts caching and the CampaignFleetView/CampaignFleetMemberView
 * travel-speed call-site patch (SSOptimizer CampaignFleetUpdateCountsMixin, CampaignFleetViewTravelSpeedMixin,
 * CampaignFleetMemberViewTravelSpeedMixin). Cache state and logic live in perf.galaxy.fleet helpers.
 */
public final class FleetCountsTransformer implements ClassFileTransformer {
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String VIEW = "com/fs/starfarer/campaign/fleet/CampaignFleetView";
    private static final String MEMBER_VIEW = "com/fs/starfarer/campaign/fleet/CampaignFleetMemberView";
    private static final String MEMBER = "com/fs/starfarer/campaign/fleet/FleetMember";
    private static final String SUPPORT = "perf/galaxy/fleet/FleetCountsCacheSupport";
    private static final String TRAVEL_SUPPORT = "perf/galaxy/fleet/FleetTravelSpeedCacheSupport";
    private static final String SAVE_CREW_SUPPORT = "perf/galaxy/fleet/FleetSaveCrewSupport";
    private static final String STAT_BONUS = "com/fs/starfarer/api/combat/StatBonus";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> classBeingRedefined,
                            final ProtectionDomain protectionDomain, final byte[] classfileBuffer) {
        try {
            if (FLEET.equals(className)) {
                return patchCampaignFleet(classfileBuffer);
            }
            if (VIEW.equals(className)) {
                return patchCampaignFleetView(classfileBuffer);
            }
            if (MEMBER_VIEW.equals(className)) {
                return patchCampaignFleetMemberView(classfileBuffer);
            }
            if (MEMBER.equals(className)) {
                return patchFleetMember(classfileBuffer);
            }
        } catch (final Throwable failure) {
            GalaxyAgent.log("fleet counts patch failed for " + className + ": " + failure);
        }
        return null;
    }

    public static byte[] patchCampaignFleet(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!FLEET.equals(node.name)) {
            return null;
        }
        final MethodNode updateCounts = method(node, "updateCounts", "()V");
        if (updateCounts == null) {
            return null;
        }
        rewriteComputeEffectiveCalls(updateCounts);
        insertVoidReturnHook(updateCounts, SUPPORT, "endUpdateCounts",
                "(Lcom/fs/starfarer/campaign/fleet/CampaignFleet;)V", false);
        insertUpdateCountsHead(updateCounts);
        final MethodNode readResolve = method(node, "readResolve", "()Ljava/lang/Object;");
        if (readResolve != null) {
            insertReturnHook(readResolve, SUPPORT, "invalidate", "(Ljava/lang/Object;)V", true);
        }
        final MethodNode clone = method(node, "clone", "()Lcom/fs/starfarer/campaign/fleet/CampaignFleet;");
        if (clone != null) {
            insertReturnHook(clone, SUPPORT, "invalidate", "(Ljava/lang/Object;)V", false);
        }
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static byte[] patchFleetMember(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!MEMBER.equals(node.name)) {
            return null;
        }
        final MethodNode writeReplace = method(node, "writeReplace", "()Ljava/lang/Object;");
        if (writeReplace == null) {
            return null;
        }
        int guards = 0;
        for (AbstractInsnNode insn : writeReplace.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            final MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && FLEET.equals(call.owner)
                    && "isAIMode".equals(call.name)
                    && "()Z".equals(call.desc)) {
                final JumpInsnNode branch = nextBranch(call);
                if (branch == null || branch.getOpcode() != Opcodes.IFEQ) {
                    continue;
                }
                final InsnList guard = new InsnList();
                guard.add(new InsnNode(Opcodes.POP));
                guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
                guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SAVE_CREW_SUPPORT,
                        "shouldClearCrewOnSave",
                        "(Lcom/fs/starfarer/api/fleet/FleetMemberAPI;)Z", false));
                guard.add(new JumpInsnNode(Opcodes.IFEQ, branch.label));
                writeReplace.instructions.insertBefore(branch, guard);
                writeReplace.instructions.remove(branch);
                guards++;
            }
        }
        if (guards != 1) {
            return null;
        }
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static JumpInsnNode nextBranch(final AbstractInsnNode from) {
        for (AbstractInsnNode insn = from.getNext(); insn != null; insn = insn.getNext()) {
            if (insn instanceof JumpInsnNode) {
                return (JumpInsnNode) insn;
            }
        }
        return null;
    }

    public static byte[] patchCampaignFleetView(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!VIEW.equals(node.name)) {
            return null;
        }
        final MethodNode advance = method(node, "advance", "(F)V");
        if (advance == null) {
            return null;
        }
        final InsnList head = new InsnList();
        head.add(new VarInsnNode(Opcodes.ALOAD, 0));
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, TRAVEL_SUPPORT, "beginAdvance",
                "(Lcom/fs/starfarer/campaign/fleet/CampaignFleetView;)V", false));
        advance.instructions.insert(head);
        insertVoidReturnHook(advance, TRAVEL_SUPPORT, "endAdvance",
                "(Lcom/fs/starfarer/campaign/fleet/CampaignFleetView;)V", false);
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    public static byte[] patchCampaignFleetMemberView(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!MEMBER_VIEW.equals(node.name)) {
            return null;
        }
        final MethodNode advance = method(node, "advance",
                "(FLcom/fs/starfarer/campaign/fleet/CampaignFleetView;)V");
        if (advance == null) {
            return null;
        }
        int replaced = 0;
        for (AbstractInsnNode insn : advance.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            final MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && FLEET.equals(call.owner)
                    && "getTravelSpeed".equals(call.name)
                    && "()F".equals(call.desc)) {
                advance.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 2));
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = TRAVEL_SUPPORT;
                call.name = "getFrameTravelSpeed";
                call.desc = "(Lcom/fs/starfarer/campaign/fleet/CampaignFleet;"
                        + "Lcom/fs/starfarer/campaign/fleet/CampaignFleetView;)F";
                call.itf = false;
                replaced++;
            }
        }
        if (replaced != 1) {
            return null;
        }
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void insertUpdateCountsHead(final MethodNode method) {
        final LabelNode miss = new LabelNode();
        final InsnList head = new InsnList();
        head.add(new VarInsnNode(Opcodes.ALOAD, 0));
        head.add(new MethodInsnNode(Opcodes.INVOKESTATIC, SUPPORT, "tryReuseCounts",
                "(Lcom/fs/starfarer/campaign/fleet/CampaignFleet;)Z", false));
        head.add(new JumpInsnNode(Opcodes.IFEQ, miss));
        head.add(new InsnNode(Opcodes.RETURN));
        head.add(miss);
        head.add(new FrameNode(Opcodes.F_SAME, 0, null, 0, null));
        method.instructions.insert(head);
    }

    private static void rewriteComputeEffectiveCalls(final MethodNode method) {
        int ordinal = 0;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) {
                continue;
            }
            final MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL
                    && STAT_BONUS.equals(call.owner)
                    && "computeEffective".equals(call.name)
                    && "(F)F".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = SUPPORT;
                call.name = ordinal == 0 ? "computeProfile" : "computeStrength";
                call.desc = "(Lcom/fs/starfarer/api/combat/StatBonus;F)F";
                call.itf = false;
                ordinal++;
            }
        }
    }

    private static void insertVoidReturnHook(final MethodNode method, final String owner,
                                             final String name, final String desc, final boolean preserveReturn) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() == Opcodes.RETURN) {
                final InsnList hook = new InsnList();
                if (preserveReturn) {
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                } else {
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                }
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, desc, false));
                method.instructions.insertBefore(insn, hook);
            }
        }
    }

    private static void insertReturnHook(final MethodNode method, final String owner,
                                         final String name, final String desc, final boolean preserveThis) {
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() == Opcodes.ARETURN) {
                final InsnList hook = new InsnList();
                if (preserveThis) {
                    hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
                } else {
                    hook.add(new InsnNode(Opcodes.DUP));
                }
                hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, owner, name, desc, false));
                method.instructions.insertBefore(insn, hook);
            }
        }
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
