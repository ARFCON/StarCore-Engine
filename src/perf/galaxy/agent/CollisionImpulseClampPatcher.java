package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

/** Clamps NaN/Inf collision impulses before velocity writes (SSOptimizer MIT). */
public final class CollisionImpulseClampPatcher {
    private static final String TARGET_CLASS = "com/fs/starfarer/combat/E/A/ooOO";
    private static final String TARGET_METHOD = "o00000";
    private static final String TARGET_DESC = "(Lcom/fs/starfarer/combat/E/B;Lcom/fs/starfarer/combat/E/B;Lorg/lwjgl/util/vector/Vector2f;)F";
    private static final String HELPER = "perf/galaxy/combat/CombatNaNGuard";

    private CollisionImpulseClampPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassReader reader = new ClassReader(classfileBuffer);
        if (!TARGET_CLASS.equals(reader.getClassName()) || countImpulseStores(reader) != 1) {
            return null;
        }
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_FRAMES) {
            @Override
            protected String getCommonSuperClass(final String type1, final String type2) {
                return "java/lang/Object";
            }
        };
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            @Override
            public MethodVisitor visitMethod(final int access, final String name, final String desc,
                                             final String signature, final String[] exceptions) {
                final MethodVisitor delegate = super.visitMethod(access, name, desc, signature, exceptions);
                if (!TARGET_METHOD.equals(name) || !TARGET_DESC.equals(desc)) {
                    return delegate;
                }
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    @Override
                    public void visitVarInsn(final int opcode, final int variable) {
                        super.visitVarInsn(opcode, variable);
                        if (opcode != Opcodes.FSTORE || variable != 16) {
                            return;
                        }
                        mv.visitVarInsn(Opcodes.FLOAD, 16);
                        mv.visitVarInsn(Opcodes.ALOAD, 0);
                        mv.visitVarInsn(Opcodes.ALOAD, 1);
                        mv.visitMethodInsn(Opcodes.INVOKESTATIC, HELPER, "shouldClampImpulse",
                                "(FLjava/lang/Object;Ljava/lang/Object;)Z", false);
                        Label proceed = new Label();
                        mv.visitJumpInsn(Opcodes.IFEQ, proceed);
                        mv.visitInsn(Opcodes.FCONST_0);
                        mv.visitInsn(Opcodes.FRETURN);
                        mv.visitLabel(proceed);
                    }
                };
            }
        }, 0);
        return writer.toByteArray();
    }

    private static int countImpulseStores(ClassReader reader) {
        final int[] count = new int[1];
        reader.accept(new ClassVisitor(Opcodes.ASM9) {
            @Override
            public MethodVisitor visitMethod(final int access, final String name, final String desc,
                                             final String signature, final String[] exceptions) {
                if (!TARGET_METHOD.equals(name) || !TARGET_DESC.equals(desc)) {
                    return null;
                }
                return new MethodVisitor(Opcodes.ASM9) {
                    @Override
                    public void visitVarInsn(final int opcode, final int variable) {
                        if (opcode == Opcodes.FSTORE && variable == 16) {
                            count[0]++;
                        }
                    }
                };
            }
        }, 0);
        return count[0];
    }
}
