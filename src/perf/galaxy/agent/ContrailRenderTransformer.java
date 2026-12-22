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

/** Skips fully transparent contrail points and optionally records inclusive render CPU time. */
public final class ContrailRenderTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/fleet/ContrailEngineV2";
    private static final String PROBE = "perf/galaxy/parallel/HotspotProbe";
    private final boolean alphaSkip;
    private final boolean diagnostics;

    public ContrailRenderTransformer() {
        this(true, true);
    }

    public ContrailRenderTransformer(final boolean alphaSkip, final boolean diagnostics) {
        this.alphaSkip = alphaSkip;
        this.diagnostics = diagnostics;
    }

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes, alphaSkip, diagnostics); } catch (Throwable failure) { GalaxyAgent.log("contrail probe patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        return patch(bytes, true, true);
    }

    public static byte[] patch(final byte[] bytes, final boolean diagnostics) {
        return patch(bytes, true, diagnostics);
    }

    public static byte[] patch(final byte[] bytes, final boolean alphaSkip, final boolean diagnostics) {
        if (bytes == null || (!alphaSkip && !diagnostics)) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("render".equals(m.name) && "(F)V".equals(m.desc)) { method = m; break; }
        if (method == null) return null;
        if (alphaSkip) {
            AbstractInsnNode hasNextLoad = null;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if ("java/util/Iterator".equals(call.owner) && "hasNext".equals(call.name) && "()Z".equals(call.desc)) {
                    AbstractInsnNode prev = insn.getPrevious();
                    while (prev != null && prev.getOpcode() < 0) prev = prev.getPrevious();
                    if (prev instanceof VarInsnNode && prev.getOpcode() == Opcodes.ALOAD) { hasNextLoad = prev; break; }
                }
            }
            if (hasNextLoad == null) return null;
            AbstractInsnNode alphaStore = findAlphaStore(method);
            if (alphaStore == null) return null;
            int alpha = ((VarInsnNode) alphaStore).var;
            LabelNode skip = new LabelNode();
            LabelNode proceed = new LabelNode();
            method.instructions.insertBefore(hasNextLoad, skip);
            InsnList guard = new InsnList();
            guard.add(new VarInsnNode(Opcodes.FLOAD, alpha));
            guard.add(new InsnNode(Opcodes.FCONST_0));
            guard.add(new InsnNode(Opcodes.FCMPL));
            guard.add(new JumpInsnNode(Opcodes.IFGT, proceed));
            if (diagnostics) guard.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "contrailSkipped", "()V", false));
            guard.add(new JumpInsnNode(Opcodes.GOTO, skip));
            guard.add(proceed);
            method.instructions.insert(alphaStore, guard);
        }
        if (diagnostics) addTiming(method);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static AbstractInsnNode findAlphaStore(MethodNode method) {
        AbstractInsnNode prev = null;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn instanceof VarInsnNode && insn.getOpcode() == Opcodes.FSTORE && prev != null
                    && prev.getOpcode() == Opcodes.FMUL) {
                AbstractInsnNode first = prev.getPrevious();
                while (first != null && first.getOpcode() < 0) first = first.getPrevious();
                AbstractInsnNode second = first == null ? null : first.getPrevious();
                while (second != null && second.getOpcode() < 0) second = second.getPrevious();
                if (first instanceof VarInsnNode && first.getOpcode() == Opcodes.FLOAD
                        && second instanceof VarInsnNode && second.getOpcode() == Opcodes.FLOAD
                        && ((VarInsnNode) second).var == ((VarInsnNode) insn).var) return insn;
            }
            if (insn.getOpcode() >= 0) prev = insn;
        }
        return null;
    }

    private static void addTiming(MethodNode method) {
        int t0 = method.maxLocals;
        method.maxLocals += 2;
        InsnList start = new InsnList();
        start.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
        start.add(new VarInsnNode(Opcodes.LSTORE, t0));
        method.instructions.insert(start);
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.RETURN) continue;
            InsnList end = new InsnList();
            end.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
            end.add(new VarInsnNode(Opcodes.LLOAD, t0));
            end.add(new InsnNode(Opcodes.LSUB));
            end.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "contrail", "(J)V", false));
            method.instructions.insertBefore(insn, end);
        }
    }
}
