package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Makes ObjectRepository.setListener idempotent when the same listener is re-assigned every frame. */
public final class ObjectRepositoryListenerTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/util/container/repo/ObjectRepository";
    private static final String DESC = "(Lcom/fs/util/container/repo/ObjectRepository$o;)V";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("repo listener patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("setListener".equals(m.name) && DESC.equals(m.desc)) { method = m; break; }
        if (method == null) return null;
        if (method.instructions.size() <= 5) {
            LabelNode set = new LabelNode();
            InsnList guard = new InsnList();
            guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
            guard.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "listener", "Lcom/fs/util/container/repo/ObjectRepository$o;"));
            guard.add(new VarInsnNode(Opcodes.ALOAD, 1));
            guard.add(new JumpInsnNode(Opcodes.IF_ACMPNE, set));
            guard.add(new org.objectweb.asm.tree.InsnNode(Opcodes.RETURN));
            guard.add(set);
            method.instructions.insert(guard);
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
