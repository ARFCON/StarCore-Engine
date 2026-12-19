package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import java.nio.charset.StandardCharsets;

/** Rewrites Math.hypot calls to perf.galaxy.math.FastMath.hypot (SSOptimizer MIT). */
public final class FastMathHypotPatcher {
    private static final String MATH = "java/lang/Math";
    private static final String FAST = "perf/galaxy/math/FastMath";
    private static final String HYPOT = "hypot";
    private static final String HYPOT_DESC = "(DD)D";
    private static final byte[] PATTERN = HYPOT.getBytes(StandardCharsets.US_ASCII);

    private FastMathHypotPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        if (classfileBuffer == null || !contains(classfileBuffer, PATTERN)) return null;
        ClassReader reader = new ClassReader(classfileBuffer);
        if (FAST.equals(reader.getClassName())) return null;
        ClassWriter writer = new ClassWriter(reader, 0);
        final boolean[] changed = new boolean[1];
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(int access, String name, String desc, String signature, String[] exceptions) {
                MethodVisitor delegate = super.visitMethod(access, name, desc, signature, exceptions);
                if (delegate == null) return null;
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    @Override
                    public void visitMethodInsn(int opcode, String owner, String method, String descriptor, boolean itf) {
                        if (opcode == Opcodes.INVOKESTATIC && MATH.equals(owner) && HYPOT.equals(method) && HYPOT_DESC.equals(descriptor)) {
                            changed[0] = true;
                            super.visitMethodInsn(opcode, FAST, HYPOT, HYPOT_DESC, false);
                            return;
                        }
                        super.visitMethodInsn(opcode, owner, method, descriptor, itf);
                    }
                };
            }
        }, 0);
        return changed[0] ? writer.toByteArray() : null;
    }

    private static boolean contains(byte[] haystack, byte[] needle) {
        int limit = haystack.length - needle.length;
        outer:
        for (int i = 0; i <= limit; i++) {
            for (int j = 0; j < needle.length; j++) {
                if (haystack[i + j] != needle[j]) continue outer;
            }
            return true;
        }
        return false;
    }
}
