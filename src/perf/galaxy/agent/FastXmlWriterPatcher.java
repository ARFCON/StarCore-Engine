package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;

/** Replaces CampaignGameManager$5.createWriter with FastUtf8XmlWriter (SSOptimizer MIT). */
public final class FastXmlWriterPatcher {
    private static final String OWNER = "com/fs/starfarer/campaign/save/CampaignGameManager$5";
    private static final String FAST = "perf/galaxy/save/FastUtf8XmlWriter";
    private static final String DESC =
            "(Ljava/io/OutputStream;)Lcom/thoughtworks/xstream/io/HierarchicalStreamWriter;";

    private FastXmlWriterPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassReader reader = new ClassReader(classfileBuffer);
        if (!OWNER.equals(reader.getClassName())) {
            return null;
        }
        ClassNode node = new ClassNode();
        reader.accept(node, 0);
        MethodNode target = null;
        for (MethodNode method : node.methods) {
            if ("createWriter".equals(method.name) && DESC.equals(method.desc)) {
                target = method;
                break;
            }
        }
        if (target == null) {
            return null;
        }
        target.instructions.clear();
        target.tryCatchBlocks.clear();
        target.localVariables = null;
        InsnList code = target.instructions;
        code.add(new TypeInsnNode(Opcodes.NEW, FAST));
        code.add(new InsnNode(Opcodes.DUP));
        code.add(new VarInsnNode(Opcodes.ALOAD, 1));
        code.add(new MethodInsnNode(Opcodes.INVOKESPECIAL, FAST, "<init>", "(Ljava/io/OutputStream;)V", false));
        code.add(new InsnNode(Opcodes.ARETURN));
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
