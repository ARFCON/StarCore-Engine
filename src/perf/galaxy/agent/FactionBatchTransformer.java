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
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Hooks CampaignEngine.advance faction loop: pre-advance factions on workers and skip vanilla calls. */
public final class FactionBatchTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/CampaignEngine";
    private static final String FACTION = "com/fs/starfarer/campaign/Faction";
    private static final String HELPER = "perf/galaxy/campaign/AggressiveFactionBatch";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("faction batch patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("advance".equals(m.name) && m.desc.startsWith("(FLcom/fs/starfarer/util/A/")) { method = m; break; }
        if (method == null) return null;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (HELPER.equals(call.owner) && "preAdvance".equals(call.name)) return null;
        }
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL || !OWNER.equals(call.owner)
                    || !"getFactionManager".equals(call.name)) continue;
            AbstractInsnNode receiver = previousReal(call);
            if (receiver == null || receiver.getOpcode() != Opcodes.ALOAD) continue;
            InsnList pre = new InsnList();
            pre.add(new VarInsnNode(Opcodes.FLOAD, 1));
            pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "preAdvance", "(F)V", false));
            method.instructions.insertBefore(receiver, pre);
            break;
        }
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() != Opcodes.INVOKEVIRTUAL || !FACTION.equals(call.owner)
                    || !"advance".equals(call.name) || !"(F)V".equals(call.desc)) continue;
            AbstractInsnNode arg = previousReal(call);
            AbstractInsnNode cast = arg == null ? null : previousReal(arg);
            AbstractInsnNode receiver = cast == null ? null : previousReal(cast);
            if (!(cast instanceof TypeInsnNode) || cast.getOpcode() != Opcodes.CHECKCAST
                    || receiver == null || receiver.getOpcode() != Opcodes.ALOAD) continue;
            LabelNode run = new LabelNode(), after = new LabelNode();
            InsnList gate = new InsnList();
            gate.add(new VarInsnNode(Opcodes.ALOAD, ((VarInsnNode) receiver).var));
            gate.add(new TypeInsnNode(Opcodes.CHECKCAST, FACTION));
            gate.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "skipIfPreAdvanced", "(Ljava/lang/Object;)Z", false));
            gate.add(new JumpInsnNode(Opcodes.IFEQ, run));
            gate.add(new JumpInsnNode(Opcodes.GOTO, after));
            gate.add(run);
            method.instructions.insertBefore(receiver, gate);
            method.instructions.insert(call, after);
            break;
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
