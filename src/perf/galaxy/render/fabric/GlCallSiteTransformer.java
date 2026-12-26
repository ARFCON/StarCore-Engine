package perf.galaxy.render.fabric;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/**
 * ASM class transformer: supported LWJGL GL calls are redirected to GLFacade; unsupported
 * "org/lwjgl/opengl/GL*" calls get a flushForRaw() barrier inserted immediately before them
 * and remain native pass-through calls. Kept unregistered in this build (GalaxyAgent wires it in
 * GalaxyAgent.java).
 */
public final class GlCallSiteTransformer implements ClassFileTransformer {
    private static final String[] EXCLUDED_PREFIXES = {
        "org/lwjgl/",
        "com/genir/",
        "org/objectweb/asm/",
        "perf/galaxy/render/fabric/",
        "perf/galaxy/agent/",
        "perf/galaxy/compat/",
        "java/",
        "javax/",
        "sun/",
        "jdk/"
    };

    public boolean shouldTransform(String internalName) {
        if (internalName == null || internalName.isEmpty()) {
            return false;
        }
        for (String prefix : EXCLUDED_PREFIXES) {
            if (internalName.startsWith(prefix)) {
                return false;
            }
        }
        return true;
    }

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (classfileBuffer == null || !shouldTransform(className)) {
            return null;
        }
        try {
            ClassReader reader = new ClassReader(classfileBuffer);
            ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
            boolean[] modified = new boolean[1];
            ClassVisitor visitor = new ClassVisitor(Opcodes.ASM9, writer) {
                @Override
                public MethodVisitor visitMethod(int access, String name, String descriptor,
                                                 String signature, String[] exceptions) {
                    MethodVisitor base = super.visitMethod(access, name, descriptor, signature, exceptions);
                    return new MethodVisitor(Opcodes.ASM9, base) {
                        @Override
                        public void visitMethodInsn(int opcode, String owner, String callName,
                                                    String callDescriptor, boolean isInterface) {
                            if (opcode == Opcodes.INVOKESTATIC && GlSubset.isGlOwner(owner)) {
                                if (GlSubset.isSupported(callName, callDescriptor)) {
                                    super.visitMethodInsn(Opcodes.INVOKESTATIC, GlSubset.FACADE,
                                        callName, callDescriptor, false);
                                    modified[0] = true;
                                    return;
                                }
                                super.visitMethodInsn(Opcodes.INVOKESTATIC, GlSubset.FACADE,
                                    "flushForRaw", "()V", false);
                                modified[0] = true;
                            }
                            super.visitMethodInsn(opcode, owner, callName, callDescriptor, isInterface);
                        }
                    };
                }
            };
            reader.accept(visitor, 0);
            return modified[0] ? writer.toByteArray() : null;
        } catch (Throwable failure) {
            return null;
        }
    }
}
