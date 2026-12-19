package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/** Adds typed Object-argument bridges so StarSystemSchedule can use MethodHandle.invokeExact. */
public final class BaseLocationBridgePatcher {
    private static final String OWNER = "com/fs/starfarer/campaign/BaseLocation";
    private static final String NEW_TYPE = "com/fs/starfarer/util/A/new";
    private static final String EVEN_NAME = "perfAdvanceEvenIfPaused";
    private static final String ADVANCE_NAME = "perfAdvance";
    private static final String BRIDGE_DESC = "(FLjava/lang/Object;)V";

    private BaseLocationBridgePatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        ensureMethod(node, EVEN_NAME, "advanceEvenIfPaused");
        ensureMethod(node, ADVANCE_NAME, "advance");
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void ensureMethod(ClassNode node, String bridgeName, String originalName) {
        for (MethodNode method : node.methods) {
            if (bridgeName.equals(method.name) && BRIDGE_DESC.equals(method.desc)) {
                return;
            }
        }
        MethodNode bridge = new MethodNode(Opcodes.ACC_PUBLIC, bridgeName, BRIDGE_DESC, null, null);
        bridge.visitCode();
        bridge.visitVarInsn(Opcodes.ALOAD, 0);
        bridge.visitVarInsn(Opcodes.FLOAD, 1);
        bridge.visitVarInsn(Opcodes.ALOAD, 2);
        bridge.visitTypeInsn(Opcodes.CHECKCAST, NEW_TYPE);
        bridge.visitMethodInsn(Opcodes.INVOKEVIRTUAL, OWNER, originalName,
                "(FLcom/fs/starfarer/util/A/new;)V", false);
        bridge.visitInsn(Opcodes.RETURN);
        bridge.visitMaxs(3, 3);
        bridge.visitEnd();
        node.methods.add(bridge);
    }
}
