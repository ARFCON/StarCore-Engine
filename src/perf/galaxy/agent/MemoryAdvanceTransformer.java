package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Short-circuits Memory.advance when both timed collections are empty; optionally counts the fast path. */
public final class MemoryAdvanceTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/rules/Memory";
    private static final String PROBE = "perf/galaxy/parallel/HotspotProbe";
    private final boolean diagnostics;

    public MemoryAdvanceTransformer() {
        this(true);
    }

    public MemoryAdvanceTransformer(final boolean diagnostics) {
        this.diagnostics = diagnostics;
    }

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes, diagnostics); } catch (Throwable failure) { GalaxyAgent.log("memory fastpath patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        return patch(bytes, true);
    }

    public static byte[] patch(final byte[] bytes, final boolean diagnostics) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        FieldNode expire = field(node, "expire");
        FieldNode require = field(node, "require");
        if (expire == null || require == null) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("advance".equals(m.name) && "(F)V".equals(m.desc)) { method = m; break; }
        if (method == null) return null;
        AbstractInsnNode anchor = null;
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof MethodInsnNode)) continue;
            MethodInsnNode call = (MethodInsnNode) insn;
            if (call.getOpcode() == Opcodes.INVOKESTATIC && "com/fs/starfarer/campaign/CampaignEngine".equals(call.owner)
                    && "getInstance".equals(call.name) && "()Lcom/fs/starfarer/campaign/CampaignEngine;".equals(call.desc)) {
                anchor = insn; break;
            }
        }
        if (anchor == null) return null;
        LabelNode cont = new LabelNode();
        InsnList fast = new InsnList();
        fast.add(new VarInsnNode(Opcodes.ALOAD, 0));
        fast.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, expire.name, expire.desc));
        fast.add(new MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/List", "isEmpty", "()Z", true));
        fast.add(new JumpInsnNode(Opcodes.IFEQ, cont));
        fast.add(new VarInsnNode(Opcodes.ALOAD, 0));
        fast.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, require.name, require.desc));
        fast.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, "java/util/LinkedHashMap", "isEmpty", "()Z", false));
        fast.add(new JumpInsnNode(Opcodes.IFEQ, cont));
        if (diagnostics) fast.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "memoryEmpty", "()V", false));
        fast.add(new InsnNode(Opcodes.RETURN));
        fast.add(cont);
        method.instructions.insertBefore(anchor, fast);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static FieldNode field(ClassNode node, String name) {
        for (FieldNode field : node.fields) if (name.equals(field.name)) return field;
        return null;
    }
}
