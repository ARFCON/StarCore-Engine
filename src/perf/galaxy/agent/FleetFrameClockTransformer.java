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
import org.objectweb.asm.tree.VarInsnNode;
import org.objectweb.asm.tree.InsnNode;

/** Advances CampaignFrameClock at the head of CampaignEngine.advance. */
public final class FleetFrameClockTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/starfarer/campaign/CampaignEngine";
    private static final String DESC = "(FLcom/fs/starfarer/util/A/new;)V";
    private static final String CLOCK = "perf/galaxy/fleet/CampaignFrameClock";

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!OWNER.equals(className)) return null;
        try {
            return patch(classfileBuffer);
        } catch (Throwable failure) {
            GalaxyAgent.log("campaign frame clock patch failed: " + failure);
            return null;
        }
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!OWNER.equals(node.name)) return null;
        MethodNode target = null;
        for (MethodNode method : node.methods) {
            if ("advance".equals(method.name) && DESC.equals(method.desc)) { target = method; break; }
        }
        if (target == null) return null;
        InsnList code = new InsnList();
        code.add(new MethodInsnNode(Opcodes.INVOKESTATIC, CLOCK, "advanceFrame", "()V", false));
        target.instructions.insert(code);
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
