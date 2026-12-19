/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * mixin/combat/ObjectRepositoryBatchRemoveMixin.java.
 */
package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Adds reentrant batch-removal order-preserving compaction to {@code ObjectRepository}.
 * Keeps {@code forFastContains}, {@code maps} and listener semantics immediate; only
 * per-category {@code ArrayList} removals are deferred and merged into one pass.
 */
public final class ObjectRepositoryBatchTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/util/container/repo/ObjectRepository";
    private static final String BATCH = "perf/galaxy/combat/BatchRemovable";
    private static final String COMPACTOR = "perf/galaxy/combat/ObjectRepositoryBatchCompactor";
    private static final String COMPACTOR_DESC = "Lperf/galaxy/combat/ObjectRepositoryBatchCompactor;";
    private static final String FIELD = "ssoptimizer$compactor";
    private static final String REMOVE_HELPER = "ssoptimizer$removeFromList";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> classBeingRedefined,
                            final ProtectionDomain protectionDomain, final byte[] classfileBuffer) {
        if (!OWNER.equals(className)) {
            return null;
        }
        try {
            return patch(classfileBuffer);
        } catch (final Throwable failure) {
            GalaxyAgent.log("object repository batch patch failed: " + failure);
            return null;
        }
    }

    public static byte[] patch(final byte[] classfileBuffer) {
        if (classfileBuffer == null) {
            return null;
        }
        final ClassNode node = new ClassNode();
        new ClassReader(classfileBuffer).accept(node, 0);
        if (!OWNER.equals(node.name) || hasField(node, FIELD)) {
            return null;
        }
        final MethodNode add = findMethod(node, "add", "(Ljava/lang/Object;)Z");
        final MethodNode remove = findMethod(node, "remove", "(Ljava/lang/Object;)Z");
        final MethodNode getList = findMethod(node, "getList", "(Ljava/lang/Class;)Ljava/util/List;");
        final MethodNode clear = findMethod(node, "clear", "()V");
        if (add == null || remove == null || getList == null || clear == null) {
            return null;
        }
        if (!node.interfaces.contains(BATCH)) {
            node.interfaces.add(BATCH);
        }
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT | Opcodes.ACC_VOLATILE,
                FIELD, COMPACTOR_DESC, null, null));
        addCompactorMethods(node);
        hookAdd(add);
        hookGetList(getList);
        hookClear(clear);
        if (!redirectRemove(remove)) {
            return null;
        }
        return writeFrames(node);
    }

    private static byte[] writeFrames(final ClassNode node) {
        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override
            protected String getCommonSuperClass(final String type1, final String type2) {
                return "java/lang/Object";
            }
        };
        node.accept(writer);
        return writer.toByteArray();
    }

    private static void hookAdd(final MethodNode method) {
        final InsnList hook = new InsnList();
        hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
        hook.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, COMPACTOR_DESC));
        hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, COMPACTOR, "beforeAddIfPresent",
                "(" + COMPACTOR_DESC + "Ljava/lang/Object;)V", false));
        method.instructions.insert(hook);
    }

    private static void hookGetList(final MethodNode method) {
        for (final AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.ARETURN) {
                continue;
            }
            final InsnList hook = new InsnList();
            hook.add(new InsnNode(Opcodes.DUP));
            hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
            hook.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, COMPACTOR_DESC));
            hook.add(new InsnNode(Opcodes.SWAP));
            hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, COMPACTOR, "compactIfDirtyIfPresent",
                    "(" + COMPACTOR_DESC + "Ljava/util/List;)V", false));
            method.instructions.insertBefore(insn, hook);
        }
    }

    private static void hookClear(final MethodNode method) {
        final InsnList hook = new InsnList();
        hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
        hook.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, COMPACTOR_DESC));
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, COMPACTOR, "onClearIfPresent",
                "(" + COMPACTOR_DESC + ")V", false));
        method.instructions.insert(hook);
    }

    private static boolean redirectRemove(final MethodNode method) {
        AbstractInsnNode call = null;
        int matches = 0;
        for (final AbstractInsnNode insn : method.instructions.toArray()) {
            if (insn.getOpcode() != Opcodes.INVOKEINTERFACE) {
                continue;
            }
            final MethodInsnNode candidate = (MethodInsnNode) insn;
            if ("java/util/List".equals(candidate.owner) && "remove".equals(candidate.name)
                    && "(Ljava/lang/Object;)Z".equals(candidate.desc)) {
                call = insn;
                matches++;
            }
        }
        if (matches != 1 || call == null) {
            return false;
        }
        final AbstractInsnNode arg2 = call.getPrevious();
        final AbstractInsnNode arg1 = arg2 == null ? null : arg2.getPrevious();
        if (!(arg1 instanceof VarInsnNode) || !(arg2 instanceof VarInsnNode)
                || arg1.getOpcode() != Opcodes.ALOAD || arg2.getOpcode() != Opcodes.ALOAD) {
            return false;
        }
        final InsnList loadOwner = new InsnList();
        loadOwner.add(new VarInsnNode(Opcodes.ALOAD, 0));
        method.instructions.insertBefore(arg1, loadOwner);
        method.instructions.set(call, new MethodInsnNode(Opcodes.INVOKESPECIAL, OWNER, REMOVE_HELPER,
                "(Ljava/util/List;Ljava/lang/Object;)Z", false));
        return true;
    }

    private static void addCompactorMethods(final ClassNode node) {
        node.methods.add(beginMethod());
        node.methods.add(endMethod());
        node.methods.add(removeHelperMethod());
    }

    private static MethodNode beginMethod() {
        final MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC,
                "ssoptimizer$beginBatchRemove", "()V", null, null);
        final Label have = new Label();
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, COMPACTOR_DESC);
        method.visitVarInsn(Opcodes.ASTORE, 1);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitJumpInsn(Opcodes.IFNONNULL, have);
        method.visitTypeInsn(Opcodes.NEW, COMPACTOR);
        method.visitInsn(Opcodes.DUP);
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, COMPACTOR, "<init>", "()V", false);
        method.visitVarInsn(Opcodes.ASTORE, 1);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitFieldInsn(Opcodes.PUTFIELD, OWNER, FIELD, COMPACTOR_DESC);
        method.visitLabel(have);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACTOR, "beginBatchRemove", "()V", false);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        return method;
    }

    private static MethodNode endMethod() {
        final MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC,
                "ssoptimizer$endBatchRemove", "()V", null, null);
        final Label done = new Label();
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, COMPACTOR_DESC);
        method.visitVarInsn(Opcodes.ASTORE, 1);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitJumpInsn(Opcodes.IFNULL, done);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACTOR, "endBatchRemove", "()V", false);
        method.visitLabel(done);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        return method;
    }

    private static MethodNode removeHelperMethod() {
        final MethodNode method = new MethodNode(Opcodes.ACC_PRIVATE, REMOVE_HELPER,
                "(Ljava/util/List;Ljava/lang/Object;)Z", null, null);
        final Label fallback = new Label();
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, COMPACTOR_DESC);
        method.visitVarInsn(Opcodes.ASTORE, 3);
        method.visitVarInsn(Opcodes.ALOAD, 3);
        method.visitJumpInsn(Opcodes.IFNULL, fallback);
        method.visitVarInsn(Opcodes.ALOAD, 3);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACTOR, "isBatchActive", "()Z", false);
        method.visitJumpInsn(Opcodes.IFEQ, fallback);
        method.visitVarInsn(Opcodes.ALOAD, 3);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitVarInsn(Opcodes.ALOAD, 2);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACTOR, "deferRemove",
                "(Ljava/util/List;Ljava/lang/Object;)V", false);
        method.visitInsn(Opcodes.ICONST_1);
        method.visitInsn(Opcodes.IRETURN);
        method.visitLabel(fallback);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitVarInsn(Opcodes.ALOAD, 2);
        method.visitMethodInsn(Opcodes.INVOKEINTERFACE, "java/util/List", "remove",
                "(Ljava/lang/Object;)Z", true);
        method.visitInsn(Opcodes.IRETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        return method;
    }

    private static boolean hasField(final ClassNode node, final String name) {
        for (final FieldNode field : node.fields) {
            if (name.equals(field.name)) {
                return true;
            }
        }
        return false;
    }

    private static MethodNode findMethod(final ClassNode node, final String name, final String desc) {
        for (final MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
