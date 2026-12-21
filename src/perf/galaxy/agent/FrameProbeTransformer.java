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
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Wraps real per-frame entry points: CampaignState.render(F) and CombatState.traverse loop back-edge. */
public final class FrameProbeTransformer implements ClassFileTransformer {
    private static final String RAW = "ssoptimizer$renderProbeRaw";
    private static final String PROBE = "perf/galaxy/parallel/FrameProbe";
    private static final String CAMPAIGN = "com/fs/starfarer/campaign/CampaignState";
    private static final String COMBAT = "com/fs/starfarer/combat/CombatState";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!CAMPAIGN.equals(className) && !COMBAT.equals(className)) return null;
        try {
            byte[] patched = patch(bytes);
            if (patched != null) GalaxyAgent.log("frame probe patched on " + className);
            return patched;
        } catch (Throwable failure) { GalaxyAgent.log("frame probe patch failed: " + className + ": " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        byte[] patched = CAMPAIGN.equals(node.name) ? patchCampaign(node) : patchCombat(node);
        if (patched == null) return null;
        return patched;
    }

    private static byte[] patchCampaign(final ClassNode node) {
        if (!CAMPAIGN.equals(node.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) if ("render".equals(m.name) && "(F)V".equals(m.desc)) { original = m; break; }
        if (original == null) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "render", "(F)V", null, original.exceptions.toArray(new String[0]));
        InsnList code = wrapper.instructions;
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "onRender", "(JLjava/lang/Object;)V", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, CAMPAIGN, RAW, "(F)V", false));
        code.add(new InsnNode(Opcodes.RETURN));
        wrapper.maxStack = 4; wrapper.maxLocals = 2;
        node.methods.add(wrapper);
        return write(node);
    }

    private static byte[] patchCombat(final ClassNode node) {
        if (!COMBAT.equals(node.name)) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("traverse".equals(m.name) && "()Ljava/lang/String;".equals(m.desc)) { method = m; break; }
        if (method == null) return null;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof MethodInsnNode) {
                MethodInsnNode call = (MethodInsnNode) insn;
                if (PROBE.equals(call.owner) && "onRender".equals(call.name)) return null;
            }
        }
        java.util.IdentityHashMap<LabelNode, Integer> labels = new java.util.IdentityHashMap<LabelNode, Integer>();
        AbstractInsnNode[] array = method.instructions.toArray();
        for (int i = 0; i < array.length; i++) if (array[i] instanceof LabelNode) labels.put((LabelNode) array[i], i);
        JumpInsnNode backEdge = null; int backIndex = -1;
        for (int i = 0; i < array.length; i++) {
            if (!(array[i] instanceof JumpInsnNode)) continue;
            JumpInsnNode jump = (JumpInsnNode) array[i];
            Integer target = labels.get(jump.label);
            if (target != null && target < i) { backEdge = jump; backIndex = i; }
        }
        if (backEdge == null) return null;
        InsnList pre = new InsnList();
        pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
        pre.add(new VarInsnNode(Opcodes.ALOAD, 0));
        pre.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "onRender", "(JLjava/lang/Object;)V", false));
        method.instructions.insertBefore(backEdge, pre);
        return write(node);
    }

    private static byte[] write(final ClassNode node) {
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
