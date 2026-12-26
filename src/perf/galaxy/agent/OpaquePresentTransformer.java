/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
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

/** Injects OpaqueSwapGuard.forceOpaque() before LWJGL's ContextGL.swapBuffers(). */
public final class OpaquePresentTransformer implements ClassFileTransformer {
    private static final String TARGET = "org/lwjgl/opengl/ContextGL";
    private static final String TARGET_METHOD = "swapBuffers";
    private static final String GUARD_OWNER = "perf/galaxy/render/OpaqueSwapGuard";
    private static final String GUARD_METHOD = "forceOpaque";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> redefined,
                            final ProtectionDomain domain, final byte[] bytes) {
        if (!TARGET.equals(className)) return null;
        try {
            return patch(bytes);
        } catch (Throwable failure) {
            GalaxyAgent.log("opaque present patch failed: " + failure);
            return null;
        }
    }

    public static byte[] patch(final byte[] bytes) {
        if (bytes == null || bytes.length == 0) return null;
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, 0);
        if (!TARGET.equals(node.name)) return null;
        boolean patched = false;
        for (MethodNode method : node.methods) {
            if (!TARGET_METHOD.equals(method.name) || !"()V".equals(method.desc)) continue;
            if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) continue;
            InsnList instructions = method.instructions;
            if (instructions.size() > 0) {
                Object first = instructions.getFirst();
                if (first instanceof MethodInsnNode) {
                    MethodInsnNode call = (MethodInsnNode) first;
                    if (GUARD_OWNER.equals(call.owner) && GUARD_METHOD.equals(call.name)) continue;
                }
            }
            instructions.insert(new MethodInsnNode(Opcodes.INVOKESTATIC, GUARD_OWNER, GUARD_METHOD, "()V", false));
            patched = true;
            break;
        }
        if (!patched) return null;
        ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_MAXS);
        node.accept(writer);
        return writer.toByteArray();
    }
}
