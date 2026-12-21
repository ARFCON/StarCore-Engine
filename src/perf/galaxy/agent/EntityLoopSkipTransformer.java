package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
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

/** Inserts a skip gate around CampaignEntity.advance in BaseLocation's entity loop (no BaseCampaignEntity transform). */
public final class EntityLoopSkipTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/BaseLocation";
    private static final String RAW = "ssoptimizer$advanceRaw";
    private static final String HELPER = "perf/galaxy/campaign/AggressiveEntityBatch";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("entity loop skip patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode target = null;
        for (MethodNode method : node.methods) if (RAW.equals(method.name)) { target = method; break; }
        if (target == null) for (MethodNode method : node.methods) if ("advance".equals(method.name) && method.desc.startsWith("(F")) { target = method; break; }
        if (target == null) return null;
        for (AbstractInsnNode insn : target.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKESTATIC && HELPER.equals(call.owner) && "skipIfPreAdvanced".equals(call.name)) return null;
        }
        for (AbstractInsnNode insn : target.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() != Opcodes.INVOKEINTERFACE || !"com/fs/starfarer/campaign/CampaignEntity".equals(call.owner)
                    || !"advance".equals(call.name) || !"(F)V".equals(call.desc)) continue;
            AbstractInsnNode arg = previousReal(call);
            AbstractInsnNode receiver = arg == null ? null : previousReal(arg);
            if (receiver == null || receiver.getOpcode() != Opcodes.ALOAD) continue;
            LabelNode callLabel = new LabelNode();
            LabelNode after = new LabelNode();
            InsnList gate = new InsnList();
            gate.add(new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) receiver).var));
            gate.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "skipIfPreAdvanced",
                    "(Lcom/fs/starfarer/campaign/CampaignEntity;)Z", false));
            gate.add(new JumpInsnNode(Opcodes.IFEQ, callLabel));
            gate.add(new JumpInsnNode(Opcodes.GOTO, after));
            gate.add(callLabel);
            target.instructions.insertBefore(receiver, gate);
            target.instructions.insert(call, after);
            ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
                @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
            };
            node.accept(writer);
            return writer.toByteArray();
        }
        return null;
    }

    private static AbstractInsnNode previousReal(AbstractInsnNode insn) {
        AbstractInsnNode current = insn.getPrevious();
        while (current != null && current.getOpcode() < 0) current = current.getPrevious();
        return current;
    }
}
