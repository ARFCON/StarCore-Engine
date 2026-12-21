package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Wraps Misc.ucFirst(String) with a thread-local cache to cut repeated StringBuilder allocations. */
public final class MiscLcFirstTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/api/util/Misc";
    private static final String RAW = "ssoptimizer$lcFirstRaw";
    private static final String DESC = "(Ljava/lang/String;)Ljava/lang/String;";
    private static final String CACHE = "perf/galaxy/campaign/StringCaseCache";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("misc lcFirst patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) if ("lcFirst".equals(m.name) && DESC.equals(m.desc)) { original = m; break; }
        if (original == null) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "lcFirst", DESC, null, null);
        LabelNode miss = new LabelNode();
        InsnList code = wrapper.instructions;
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CACHE, "getLower", "(Ljava/lang/String;)Ljava/lang/String;", false));
        code.add(new VarInsnNode(Opcodes.ASTORE, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new JumpInsnNode(Opcodes.IFNULL, miss));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new org.objectweb.asm.tree.InsnNode(Opcodes.ARETURN));
        code.add(miss);
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, OWNER, RAW, DESC, false));
        code.add(new VarInsnNode(Opcodes.ASTORE, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CACHE, "putLower", "(Ljava/lang/String;Ljava/lang/String;)V", false));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new org.objectweb.asm.tree.InsnNode(Opcodes.ARETURN));
        wrapper.maxStack = 2; wrapper.maxLocals = 2;
        node.methods.add(wrapper);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
