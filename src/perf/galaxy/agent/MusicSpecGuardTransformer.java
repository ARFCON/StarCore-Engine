package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Guards against a missing music set spec (mod/old-save music id) killing encounter startup. */
public final class MusicSpecGuardTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/D/class";
    private static final String TARGET_METHOD = "null";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!OWNER.equals(className)) return null;
        try { return patch(bytes); } catch (Throwable failure) { GalaxyAgent.log("music spec guard patch failed: " + failure); return null; }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null) return null;
        ClassNode node = new ClassNode(); new ClassReader(bytes).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        boolean changed = false;
        for (MethodNode method : node.methods) {
            if (!TARGET_METHOD.equals(method.name) || !"()V".equals(method.desc)) continue;
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                if (!(insn instanceof MethodInsnNode)) continue;
                MethodInsnNode call = (MethodInsnNode) insn;
                if (!"com/fs/starfarer/loading/SpecStore".equals(call.owner) || !"o00000".equals(call.name)) continue;
                AbstractInsnNode cast = call.getNext();
                AbstractInsnNode put = cast == null ? null : cast.getNext();
                if (!(cast instanceof TypeInsnNode) || !(put instanceof FieldInsnNode)) continue;
                if (((TypeInsnNode) cast).getOpcode() != Opcodes.CHECKCAST || !(put.getOpcode() == Opcodes.PUTFIELD)) continue;
                FieldInsnNode field = (FieldInsnNode) put;
                if (!OWNER.equals(field.owner)) continue;
                LabelNode cont = new LabelNode();
                InsnList guard = new InsnList();
                guard.add(new VarInsnNode(Opcodes.ALOAD, 0));
                guard.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, field.name, field.desc));
                guard.add(new JumpInsnNode(Opcodes.IFNONNULL, cont));
                guard.add(new InsnNode(Opcodes.RETURN));
                guard.add(cont);
                method.instructions.insert(field, guard);
                changed = true;
                break;
            }
        }
        if (!changed) return null;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override protected String getCommonSuperClass(String type1, String type2) { return "java/lang/Object"; }
        };
        node.accept(writer);
        return writer.toByteArray();
    }
}
