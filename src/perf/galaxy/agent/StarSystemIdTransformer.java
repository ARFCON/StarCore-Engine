package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Replaces StarSystem.getId()'s repeated toLowerCase with a cached lookup. */
public final class StarSystemIdTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/StarSystem";
    private static final String CACHE = "perf/galaxy/campaign/StarSystemIdCache";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("star system id patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("getId".equals(m.name) && "()Ljava/lang/String;".equals(m.desc)) { method = m; break; }
        if (method == null) return null;
        method.instructions.clear();
        method.tryCatchBlocks.clear();
        InsnList code = method.instructions;
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "baseName", "Ljava/lang/String;"));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CACHE, "get", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/String;", false));
        code.add(new InsnNode(Opcodes.ARETURN));
        method.maxStack = 2; method.maxLocals = 1;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
