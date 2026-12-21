package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Mod-callback-safe campaign parallel phase:
 * - BaseLocation.advance wraps the original, beginning/flushing FleetViewBatch around it.
 * - CampaignFleet.advance's single fleetView.advance call is redirected to FleetViewBatch.enqueue.
 * Only visual view/contrail advancement is batched; all mod simulation callbacks stay on main.
 */
public final class FleetViewBatchTransformer implements ClassFileTransformer {
    private static final String BASE_LOCATION = "com/fs/starfarer/campaign/BaseLocation";
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String VIEW = "com/fs/starfarer/campaign/fleet/CampaignFleetView";
    private static final String HELPER = "perf/galaxy/campaign/FleetViewBatch";
    private static final String RAW = "ssoptimizer$advanceRaw";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        try {
            if (BASE_LOCATION.equals(className)) return patchLocation(bytes);
            if (FLEET.equals(className)) return patchFleet(bytes);
        } catch (Throwable failure) { GalaxyAgent.log("fleet view batch patch failed: " + className + ": " + failure); }
        return null;
    }

    private static byte[] patchLocation(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!BASE_LOCATION.equals(node.name)) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) {
            if ("advance".equals(m.name) && m.desc.startsWith("(FL") && m.desc.endsWith(")V")) { original = m; break; }
        }
        if (original == null) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "advance", original.desc, null, null);
        InsnList code = wrapper.instructions;
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/campaign/AggressiveFleetBatch", "preAdvance",
                "(Lcom/fs/starfarer/campaign/BaseLocation;F)V", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/campaign/AggressiveMarketBatch", "preAdvanceEntitiesAuto",
                "(Lcom/fs/starfarer/campaign/BaseLocation;F)V", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/campaign/AggressiveEntityBatch", "preAdvanceEntities",
                "(Lcom/fs/starfarer/campaign/BaseLocation;F)V", false));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/batch/FrameBatch", "commitCurrentLocation", "()V", false));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "begin", "()V", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, BASE_LOCATION, RAW, original.desc, false));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/campaign/AggressiveFleetBatch", "end", "()V", false));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/campaign/AggressiveMarketBatch", "finishEntitiesAuto", "()V", false));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "perf/galaxy/campaign/AggressiveEntityBatch", "finishEntities", "()V", false));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "flush", "()V", false));
        code.add(new InsnNode(Opcodes.RETURN));
        wrapper.maxStack = 3; wrapper.maxLocals = 3;
        node.methods.add(wrapper);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS); node.accept(writer);
        return writer.toByteArray();
    }

    private static byte[] patchFleet(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!FLEET.equals(node.name)) return null;
        MethodNode advance = null;
        for (MethodNode m : node.methods) if ("advance".equals(m.name) && "(F)V".equals(m.desc)) { advance = m; break; }
        if (advance == null) return null;
        int replaced = 0;
        for (AbstractInsnNode insn : advance.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKEVIRTUAL && VIEW.equals(call.owner)
                    && "advance".equals(call.name) && "(F)V".equals(call.desc)) {
                call.setOpcode(Opcodes.INVOKESTATIC);
                call.owner = HELPER; call.name = "enqueue";
                call.desc = "(L" + VIEW + ";F)V";
                replaced++;
            }
        }
        if (replaced != 1) return null;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS); node.accept(writer);
        return writer.toByteArray();
    }
}
