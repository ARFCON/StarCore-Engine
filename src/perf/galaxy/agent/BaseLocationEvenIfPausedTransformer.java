package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Wraps BaseLocation.advanceEvenIfPaused to skip duplicated entity light/indicator loop when unpaused. */
public final class BaseLocationEvenIfPausedTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/BaseLocation";
    private static final String RAW = "ssoptimizer$advanceEvenIfPausedRaw";
    private static final String HELPER = "perf/galaxy/campaign/BaseLocationFastAdvance";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("base location advance patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) {
            if ("advanceEvenIfPaused".equals(m.name) && m.desc.startsWith("(FL") && m.desc.endsWith(")V")) { original = m; break; }
        }
        if (original == null) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "advanceEvenIfPaused", original.desc, null, null);
        InsnList code = wrapper.instructions;
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, HELPER, "run",
                "(Lcom/fs/starfarer/campaign/BaseLocation;FLjava/lang/Object;)V", false));
        code.add(new InsnNode(Opcodes.RETURN));
        wrapper.maxStack = 3; wrapper.maxLocals = 3;
        node.methods.add(wrapper);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
