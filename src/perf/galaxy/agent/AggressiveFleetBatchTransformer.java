package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Wraps CampaignFleet.advance with the opt-in AggressiveFleetBatch skip check. */
public final class AggressiveFleetBatchTransformer implements ClassFileTransformer {
    private static final String FLEET = "com/fs/starfarer/campaign/fleet/CampaignFleet";
    private static final String DESC = "(F)V";
    private static final String RAW = "ssoptimizer$aggressiveAdvanceRaw";
    private static final String HELPER = "perf/galaxy/campaign/AggressiveFleetBatch";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!FLEET.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("aggressive fleet patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!FLEET.equals(node.name)) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) if ("advance".equals(m.name) && DESC.equals(m.desc)) { original = m; break; }
        if (original == null) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "advance", DESC, null, null);
        InsnList code = wrapper.instructions;
        LabelNode run = new LabelNode();
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "skipIfPreAdvanced",
                "(Lcom/fs/starfarer/campaign/fleet/CampaignFleet;)Z", false));
        code.add(new JumpInsnNode(Opcodes.IFEQ, run));
        code.add(new InsnNode(Opcodes.RETURN));
        code.add(run);
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, FLEET, RAW, DESC, false));
        code.add(new InsnNode(Opcodes.RETURN));
        wrapper.maxStack = 2; wrapper.maxLocals = 2;
        node.methods.add(wrapper);
        // Branch requires stack-map frames; COMPUTE_FRAMES with Object common super is safe here.
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String type1, String type2) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
