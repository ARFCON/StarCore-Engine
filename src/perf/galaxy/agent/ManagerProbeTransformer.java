package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.IntInsnNode;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Wraps selected CampaignEngine manager advance methods with timing probes. */
public final class ManagerProbeTransformer implements ClassFileTransformer {
    private static final String PROBE = "perf/galaxy/parallel/HotspotProbe";
    private static final String[] CLASSES = {
        "com/fs/starfarer/campaign/econ/Economy",
        "com/fs/starfarer/rpg/ImportantPeople",
        "com/fs/starfarer/campaign/Faction"
    };
    private static final String RAW = "ssoptimizer$managerProbeRaw";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        int id = -1;
        for (int i = 0; i < CLASSES.length; i++) if (CLASSES[i].equals(className)) id = i;
        if (id < 0) return null;
        try {
            byte[] patched = patch(bytes, className, id);
            if (patched != null) GalaxyAgent.log("manager probe patched on " + className);
            return patched;
        } catch (Throwable failure) { GalaxyAgent.log("manager probe patch failed: " + className + ": " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes, final String owner, final int id) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!owner.equals(node.name)) return null;
        for (MethodNode m : node.methods) if (RAW.equals(m.name)) return null;
        MethodNode original = null;
        for (MethodNode m : node.methods) if ("advance".equals(m.name) && "(F)V".equals(m.desc)) { original = m; break; }
        if (original == null) return null;
        original.name = RAW;
        MethodNode wrapper = new MethodNode(original.access, "advance", "(F)V", null, null);
        InsnList code = wrapper.instructions;
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
        code.add(new VarInsnNode(Opcodes.LSTORE, 2));
        code.add(new VarInsnNode(Opcodes.ALOAD, 0));
        code.add(new VarInsnNode(Opcodes.FLOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner, RAW, "(F)V", false));
        code.add(new IntInsnNode(Opcodes.BIPUSH, id));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, "java/lang/System", "nanoTime", "()J", false));
        code.add(new VarInsnNode(Opcodes.LLOAD, 2));
        code.add(new InsnNode(Opcodes.LSUB));
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, PROBE, "manager", "(IJ)V", false));
        code.add(new InsnNode(Opcodes.RETURN));
        wrapper.maxStack = 5; wrapper.maxLocals = 4;
        node.methods.add(wrapper);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
