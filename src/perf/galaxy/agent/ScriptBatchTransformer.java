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
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Hooks CampaignEngine.advance: pre-advance engine scripts on workers, skip vanilla advance calls via gate. */
public final class ScriptBatchTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/CampaignEngine";
    private static final String API = "com/fs/starfarer/api/EveryFrameScript";
    private static final String HELPER = "perf/galaxy/campaign/AggressiveScriptBatch";
    private static final String ANCHOR = "Engine-level scripts";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("script batch patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("advance".equals(m.name) && m.desc.startsWith("(FLcom/fs/starfarer/util/A/")) { method = m; break; }
        if (method == null) return null;
        InsnList insns = method.instructions;
        for (AbstractInsnNode insn : insns.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKESTATIC && HELPER.equals(call.owner) && "preAdvance".equals(call.name)) return null;
        }
        AbstractInsnNode anchor = null;
        for (AbstractInsnNode insn : insns.toArray()) {
            if (insn instanceof LdcInsnNode && ANCHOR.equals(((LdcInsnNode) insn).cst)) { anchor = insn; break; }
        }
        if (anchor == null) return null;
        LabelNode callLabel = new LabelNode();
        InsnList pre = new InsnList();
        pre.add(new VarInsnNode(Opcodes.ALOAD, 0));
        pre.add(new VarInsnNode(Opcodes.FLOAD, 1));
        pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "preAdvance",
                "(Lcom/fs/starfarer/campaign/CampaignEngine;F)V", false));
        insns.insertBefore(anchor, pre);
        for (AbstractInsnNode insn : insns.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() != Opcodes.INVOKEINTERFACE || !API.equals(call.owner)
                    || !"advance".equals(call.name) || !"(F)V".equals(call.desc)) continue;
            AbstractInsnNode arg = previousReal(call);
            AbstractInsnNode receiver = arg == null ? null : previousReal(arg);
            if (receiver == null || receiver.getOpcode() != Opcodes.ALOAD) continue;
            LabelNode run = new LabelNode();
            LabelNode after = new LabelNode();
            InsnList gate = new InsnList();
            gate.add(new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) receiver).var));
            gate.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "skipIfPreAdvanced",
                    "(Lcom/fs/starfarer/api/EveryFrameScript;)Z", false));
            gate.add(new JumpInsnNode(Opcodes.IFEQ, run));
            gate.add(new JumpInsnNode(Opcodes.GOTO, after));
            gate.add(run);
            insns.insertBefore(receiver, gate);
            insns.insert(call, after);
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static AbstractInsnNode previousReal(AbstractInsnNode insn) {
        AbstractInsnNode current = insn.getPrevious();
        while (current != null && current.getOpcode() < 0) current = current.getPrevious();
        return current;
    }
}
