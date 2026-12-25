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
import org.objectweb.asm.tree.TryCatchBlockNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Fail-open guard for Moci's SparkRenderer: a real LWJGL/ARB call on a thread without
 * an OpenGL context (e.g. Fast Rendering's async render thread) must not crash combat.
 * The first Throwable disables only this renderer and is logged once; later frames return.
 */
public final class MociRenderGuardTransformer implements ClassFileTransformer {
    private static final String CLASS_SUFFIX = "Moci_MeleeHitEffects$SparkRenderer";
    private static final String GUARD_OWNER = "perf/galaxy/render/MociRenderGuard";
    private static final String FAILED_FIELD = "ss$failed";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (className == null || !className.endsWith(CLASS_SUFFIX)) return null;
        try {
            return patch(bytes);
        } catch (Throwable failure) {
            GalaxyAgent.log("moci render guard patch failed: " + failure);
            return null;
        }
    }

    /** Returns patched bytes, or null when this is not a compatible Moci SparkRenderer / already patched. */
    public static byte[] patch(final byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (node.name == null || !node.name.endsWith(CLASS_SUFFIX)) return null;
        for (FieldNode field : node.fields) {
            if (FAILED_FIELD.equals(field.name)) return null;
        }
        boolean patched = false;
        for (MethodNode method : node.methods) {
            boolean render = "render".equals(method.name);
            boolean cleanup = "deleteGpu".equals(method.name) || "cleanup".equals(method.name);
            if ((!render && !cleanup) || !method.desc.endsWith(")V")) continue;
            if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE | Opcodes.ACC_STATIC)) != 0) continue;
            addGuard(node.name, method, render);
            patched = true;
        }
        if (!patched) return null;
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE, FAILED_FIELD, "Z", null, null));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(final String a, final String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void addGuard(final String owner, final MethodNode method, final boolean skipWhenFailed) {
        AbstractInsnNode first = method.instructions.getFirst();
        if (first == null) return;
        LabelNode start = new LabelNode();
        method.instructions.insertBefore(first, start);
        LabelNode end = new LabelNode();
        method.instructions.add(end);
        LabelNode handler = new LabelNode();
        InsnList catchBlock = new InsnList();
        catchBlock.add(handler);
        catchBlock.add(new InsnNode(Opcodes.DUP));
        catchBlock.add(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD_OWNER, "onFailure", "(Ljava/lang/Throwable;)V", false));
        catchBlock.add(new InsnNode(Opcodes.POP));
        catchBlock.add(new VarInsnNode(Opcodes.ALOAD, 0));
        catchBlock.add(new InsnNode(Opcodes.ICONST_1));
        catchBlock.add(new FieldInsnNode(Opcodes.PUTFIELD, owner, FAILED_FIELD, "Z"));
        catchBlock.add(new InsnNode(Opcodes.RETURN));
        method.instructions.add(catchBlock);
        method.tryCatchBlocks.add(new TryCatchBlockNode(start, end, handler, "java/lang/Throwable"));
        if (skipWhenFailed)
        {
            LabelNode proceed = new LabelNode();
            InsnList entry = new InsnList();
            entry.add(new VarInsnNode(Opcodes.ALOAD, 0));
            entry.add(new FieldInsnNode(Opcodes.GETFIELD, owner, FAILED_FIELD, "Z"));
            entry.add(new JumpInsnNode(Opcodes.IFEQ, proceed));
            entry.add(new InsnNode(Opcodes.RETURN));
            entry.add(proceed);
            method.instructions.insertBefore(start, entry);
        }
    }
}
