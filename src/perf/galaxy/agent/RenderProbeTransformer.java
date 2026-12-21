package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Counts Genir renderer bridge commands entering Frame.add. */
public final class RenderProbeTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/genir/renderer/bridge/context/Frame";
    private static final String PROBE = "perf/galaxy/parallel/RenderProbe";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("render probe patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        int patched = 0;
        for (MethodNode method : node.methods) {
            if (!"add".equals(method.name) || !method.desc.startsWith("(Lcom/genir/renderer/bridge/interfaces/GLCommand;")) continue;
            InsnList code = new InsnList();
            code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "command", "()V", false));
            method.instructions.insert(code);
            patched++;
        }
        if (patched == 0) return null;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
