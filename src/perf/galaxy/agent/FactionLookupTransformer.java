package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Wraps FactionManager.getFaction(String) with a 64-slot thread-local lookup cache. */
public final class FactionLookupTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/FactionManager";
    private static final String RAW = "ssoptimizer$getFactionRaw";
    private static final String DESC = "(Ljava/lang/String;)Lcom/fs/starfarer/campaign/Faction;";
    private static final String CACHE = "perf/galaxy/campaign/FactionLookupCache";
    private static final String FACTION = "com/fs/starfarer/campaign/Faction";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("faction lookup patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) if ("getFaction".equals(m.name) && DESC.equals(m.desc)) { original = m; break; }
        if (original == null) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "getFaction", DESC, null, null);
        LabelNode miss = new LabelNode();
        LabelNode done = new LabelNode();
        InsnList code = wrapper.instructions;
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CACHE, "get", "(Ljava/lang/Object;Ljava/lang/String;)Ljava/lang/Object;", false));
        code.add(new VarInsnNode(Opcodes.ASTORE, 2));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new JumpInsnNode(Opcodes.IFNULL, miss));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new TypeInsnNode(Opcodes.CHECKCAST, FACTION));
        code.add(new InsnNode(Opcodes.ARETURN));
        code.add(miss);
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, OWNER, RAW, DESC, false));
        code.add(new VarInsnNode(Opcodes.ASTORE, 2));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new JumpInsnNode(Opcodes.IFNULL, done));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CACHE, "put", "(Ljava/lang/Object;Ljava/lang/String;Ljava/lang/Object;)V", false));
        code.add(done);
        code.add(new VarInsnNode(Opcodes.ALOAD, 2));
        code.add(new InsnNode(Opcodes.ARETURN));
        wrapper.maxStack = 4; wrapper.maxLocals = 3;
        node.methods.add(wrapper);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
