package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Replaces new Vector2f(...) in ContrailEngineV2.render with ContrailScratch ring reuse. */
public final class ContrailScratchTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/fleet/ContrailEngineV2";
    private static final String VEC = "org/lwjgl/util/vector/Vector2f";
    private static final String READABLE = "Lorg/lwjgl/util/vector/ReadableVector2f;";
    private static final String SCRATCH = "perf/galaxy/parallel/ContrailScratch";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("contrail scratch patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode method = null;
        for (MethodNode m : node.methods) if ("render".equals(m.name) && "(F)V".equals(m.desc)) { method = m; break; }
        if (method == null) return null;
        List<Object[]> replacements = new ArrayList<Object[]>();
        for (AbstractInsnNode insn : method.instructions.toArray()) {
            if (!(insn instanceof org.objectweb.asm.tree.TypeInsnNode)) continue;
            org.objectweb.asm.tree.TypeInsnNode type = (org.objectweb.asm.tree.TypeInsnNode) insn;
            if (type.getOpcode() != Opcodes.NEW || !VEC.equals(type.desc)) continue;
            AbstractInsnNode dup = nextReal(insn);
            if (dup == null || dup.getOpcode() != Opcodes.DUP) continue;
            MethodInsnNode init = null;
            for (AbstractInsnNode scan = nextReal(dup); scan != null; scan = nextReal(scan)) {
                if (scan instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) scan;
                    if (VEC.equals(call.owner) && "<init>".equals(call.name)) { init = call; break; }
                }
                if (scan instanceof org.objectweb.asm.tree.TypeInsnNode && scan.getOpcode() == Opcodes.NEW) break;
            }
            if (init == null) continue;
            if ("()V".equals(init.desc)) replacements.add(new Object[]{insn, dup, init, "zero", "()Lorg/lwjgl/util/vector/Vector2f;"});
            else if (("(" + READABLE + ")V").equals(init.desc)) replacements.add(new Object[]{insn, dup, init, "copy", "(" + READABLE + ")Lorg/lwjgl/util/vector/Vector2f;"});
        }
        if (replacements.isEmpty()) return null;
        for (Object[] r : replacements) {
            AbstractInsnNode type = (AbstractInsnNode) r[0], dup = (AbstractInsnNode) r[1];
            MethodInsnNode init = (MethodInsnNode) r[2];
            String name = (String) r[3], desc = (String) r[4];
            method.instructions.remove(type);
            method.instructions.remove(dup);
            method.instructions.set(init, new MethodInsnNode(Opcodes.INVOKESTATIC, SCRATCH, name, desc, false));
        }
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String a, String b) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static AbstractInsnNode nextReal(AbstractInsnNode insn) {
        AbstractInsnNode current = insn.getNext();
        while (current != null && current.getOpcode() < 0) current = current.getNext();
        return current;
    }
}
