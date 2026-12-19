package perf.galaxy.agent;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassVisitor;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.MethodVisitor;

/** Adds StatMutationBridge generation tracking to MutableStat (SSOptimizer MutableStatMutationMixin). */
public final class StatMutationPatcher {
    private static final String OWNER = "com/fs/starfarer/api/combat/MutableStat";
    private static final String BRIDGE = "perf/galaxy/stat/StatMutationBridge";
    private static final String SUPPORT = "perf/galaxy/stat/StatMutationSupport";
    private static final String FIELD = "ssoptimizer$mutationGeneration";
    private static final String NEEDS_RECOMPUTE = "needsRecompute";

    private StatMutationPatcher() {
    }

    public static byte[] patch(byte[] classfileBuffer) {
        ClassReader reader = new ClassReader(classfileBuffer);
        if (!OWNER.equals(reader.getClassName())) return null;
        ClassWriter writer = new ClassWriter(reader, ClassWriter.COMPUTE_MAXS);
        reader.accept(new ClassVisitor(Opcodes.ASM9, writer) {
            private boolean hasField;
            private boolean hasGet;
            private boolean hasMark;
            private boolean hasOn;
            @Override
            public void visit(final int version, final int access, final String name, final String signature,
                              final String superName, final String[] interfaces) {
                String[] next = interfaces;
                boolean present = false;
                for (String itf : interfaces) if (BRIDGE.equals(itf)) present = true;
                if (!present) {
                    next = new String[interfaces.length + 1];
                    System.arraycopy(interfaces, 0, next, 0, interfaces.length);
                    next[interfaces.length] = BRIDGE;
                }
                super.visit(version, access, name, signature, superName, next);
            }
            @Override
            public org.objectweb.asm.FieldVisitor visitField(final int access, final String name, final String desc,
                                                               final String signature, final Object value) {
                if (FIELD.equals(name)) hasField = true;
                return super.visitField(access, name, desc, signature, value);
            }
            @Override
            public MethodVisitor visitMethod(final int access, final String name, final String desc,
                                             final String signature, final String[] exceptions) {
                if ("ssoptimizer$getMutationGeneration".equals(name) && "()I".equals(desc)) hasGet = true;
                if ("ssoptimizer$markMutatedFromExternal".equals(name) && "()V".equals(desc)) hasMark = true;
                if ("ssoptimizer$onMutated".equals(name) && "()V".equals(desc)) hasOn = true;
                MethodVisitor delegate = super.visitMethod(access, name, desc, signature, exceptions);
                return new MethodVisitor(Opcodes.ASM9, delegate) {
                    @Override
                    public void visitFieldInsn(final int opcode, final String owner, final String field,
                                              final String descriptor) {
                        if (opcode == Opcodes.PUTFIELD && OWNER.equals(owner) && NEEDS_RECOMPUTE.equals(field) && "Z".equals(descriptor)) {
                            super.visitInsn(Opcodes.DUP2);
                            super.visitFieldInsn(opcode, owner, field, descriptor);
                            super.visitMethodInsn(Opcodes.INVOKESTATIC, SUPPORT, "afterNeedsRecomputeWrite",
                                    "(Ljava/lang/Object;Z)V", false);
                            return;
                        }
                        super.visitFieldInsn(opcode, owner, field, descriptor);
                    }
                };
            }
            @Override
            public void visitEnd() {
                if (!hasField) {
                    super.visitField(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT, FIELD, "I", null, null).visitEnd();
                }
                if (!hasGet) {
                    MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC, "ssoptimizer$getMutationGeneration", "()I", null, null);
                    m.visitCode(); m.visitVarInsn(Opcodes.ALOAD, 0);
                    m.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, "I");
                    m.visitLdcInsn(65535); m.visitInsn(Opcodes.IAND); m.visitInsn(Opcodes.IRETURN);
                    m.visitMaxs(0, 0); m.visitEnd();
                }
                if (!hasMark) {
                    MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC, "ssoptimizer$markMutatedFromExternal", "()V", null, null);
                    m.visitCode(); m.visitVarInsn(Opcodes.ALOAD, 0);
                    m.visitInsn(Opcodes.DUP); m.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, "I");
                    m.visitInsn(Opcodes.ICONST_1); m.visitInsn(Opcodes.IADD);
                    m.visitFieldInsn(Opcodes.PUTFIELD, OWNER, FIELD, "I");
                    m.visitVarInsn(Opcodes.ALOAD, 0);
                    m.visitMethodInsn(Opcodes.INVOKEVIRTUAL, OWNER, "ssoptimizer$onMutated", "()V", false);
                    m.visitInsn(Opcodes.RETURN); m.visitMaxs(0, 0); m.visitEnd();
                }
                if (!hasOn) {
                    MethodVisitor m = super.visitMethod(Opcodes.ACC_PUBLIC, "ssoptimizer$onMutated", "()V", null, null);
                    m.visitCode(); m.visitInsn(Opcodes.RETURN); m.visitMaxs(0, 0); m.visitEnd();
                }
                super.visitEnd();
            }
        }, 0);
        return writer.toByteArray();
    }
}
