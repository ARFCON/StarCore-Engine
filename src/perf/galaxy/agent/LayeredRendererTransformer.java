/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * mixin/combat/LayeredRendererFastMixin.java + common/combat/LayeredRendererIndex.java.
 */
package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;
import java.util.function.Consumer;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.VarInsnNode;

/**
 * Adds the object-to-layer reverse index and batch-removal compaction to
 * {@code LayeredRenderer}; add dedupe becomes O(1) and remove only touches the
 * layers that actually hold the item.
 */
public final class LayeredRendererTransformer implements ClassFileTransformer {
    private static final String OWNER = "com/fs/graphics/LayeredRenderer";
    private static final String BATCH = "perf/galaxy/combat/BatchRemovable";
    private static final String INDEX = "perf/galaxy/combat/LayeredRendererIndex";
    private static final String INDEX_DESC = "Lperf/galaxy/combat/LayeredRendererIndex;";
    private static final String FIELD = "ssoptimizer$index";
    private static final String INDEX_METHOD = "ssoptimizer$index";
    private static final String LAYERS_DESC = "Ljava/util/Map;";
    private static final String ENUM_DESC = "Ljava/lang/Enum;";
    private static final String LIST_DESC = "Ljava/util/List;";
    private static final String RENDERABLE = "Lcom/fs/graphics/LayeredRenderable;";
    private static final String INDEX_NEW_DESC = "(Ljava/lang/Class;)V";

    @Override
    public byte[] transform(final ClassLoader loader, final String className, final Class<?> classBeingRedefined,
                            final ProtectionDomain protectionDomain, final byte[] classfileBuffer) {
        if (!OWNER.equals(className)) {
            return null;
        }
        try {
            return patch(classfileBuffer);
        } catch (final Throwable failure) {
            GalaxyAgent.log("layered renderer patch failed: " + failure);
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
        if (!hasMethod(node, "add", "(" + RENDERABLE + ")V")
                || !hasMethod(node, "remove", "(" + RENDERABLE + ")V")
                || !hasMethod(node, "clearLayer", "(" + ENUM_DESC + ")V")
                || !hasMethod(node, "clearAll", "()V")
                || !hasMethod(node, "getList", "(" + ENUM_DESC + ")" + LIST_DESC)) {
            return null;
        }
        if (!node.interfaces.contains(BATCH)) {
            node.interfaces.add(BATCH);
        }
        node.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_TRANSIENT | Opcodes.ACC_VOLATILE,
                FIELD, INDEX_DESC, null, null));
        node.methods.add(indexMethod());
        node.methods.add(beginMethod());
        node.methods.add(endMethod());
        replaceIndexedMethods(node);
        hookGetList(node);
        return writeFrames(node);
    }

    private static void replaceIndexedMethods(final ClassNode node) {
        replaceMethod(node, "add", "(" + RENDERABLE + ")V", LayeredRendererTransformer::emitAdd);
        replaceMethod(node, "remove", "(" + RENDERABLE + ")V", LayeredRendererTransformer::emitRemove);
        replaceMethod(node, "clearLayer", "(" + ENUM_DESC + ")V", LayeredRendererTransformer::emitClearLayer);
        replaceMethod(node, "clearAll", "()V", LayeredRendererTransformer::emitClearAll);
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

    private static MethodNode indexMethod() {
        final MethodNode method = new MethodNode(Opcodes.ACC_PRIVATE, INDEX_METHOD,
                "()" + INDEX_DESC, null, null);
        final Label have = new Label();
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, INDEX_DESC);
        method.visitInsn(Opcodes.DUP);
        method.visitJumpInsn(Opcodes.IFNONNULL, have);
        method.visitInsn(Opcodes.POP);
        method.visitTypeInsn(Opcodes.NEW, INDEX);
        method.visitInsn(Opcodes.DUP);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, "layerEnumClass", "Ljava/lang/Class;");
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, INDEX, "<init>", INDEX_NEW_DESC, false);
        method.visitVarInsn(Opcodes.ASTORE, 1);
        emitBackfillAndStore(method);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitInsn(Opcodes.ARETURN);
        method.visitLabel(have);
        method.visitInsn(Opcodes.ARETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        return method;
    }

    private static void emitBackfillAndStore(final MethodNode method) {
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, "layers", LAYERS_DESC);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, INDEX, "backfillFromLayers", "(Ljava/util/Map;)V", false);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitVarInsn(Opcodes.ALOAD, 1);
        method.visitFieldInsn(Opcodes.PUTFIELD, OWNER, FIELD, INDEX_DESC);
    }

    private static MethodNode beginMethod() {
        final MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC,
                "ssoptimizer$beginBatchRemove", "()V", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitMethodInsn(Opcodes.INVOKESPECIAL, OWNER, INDEX_METHOD, "()" + INDEX_DESC, false);
        method.visitMethodInsn(Opcodes.INVOKEVIRTUAL, INDEX, "beginBatchRemove", "()V", false);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        return method;
    }

    private static MethodNode endMethod() {
        final MethodNode method = new MethodNode(Opcodes.ACC_PUBLIC,
                "ssoptimizer$endBatchRemove", "()V", null, null);
        method.visitCode();
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, FIELD, INDEX_DESC);
        method.visitVarInsn(Opcodes.ALOAD, 0);
        method.visitFieldInsn(Opcodes.GETFIELD, OWNER, "layers", LAYERS_DESC);
        method.visitMethodInsn(Opcodes.INVOKESTATIC, INDEX, "endBatchRemoveIfPresent",
                "(" + INDEX_DESC + "Ljava/util/Map;)V", false);
        method.visitInsn(Opcodes.RETURN);
        method.visitMaxs(0, 0);
        method.visitEnd();
        return method;
    }

    private static void emitAdd(final MethodVisitor mv) {
        final Label done = new Label();
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, "com/fs/graphics/LayeredRenderable",
                "getActiveLayers", "()Ljava/util/EnumSet;", true);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitJumpInsn(Opcodes.IFNULL, done);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, OWNER, INDEX_METHOD, "()" + INDEX_DESC, false);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, OWNER, "layers", LAYERS_DESC);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, INDEX, "add",
                "(Ljava/lang/Object;Ljava/util/EnumSet;Ljava/util/Map;)V", false);
        mv.visitLabel(done);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private static void emitRemove(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, OWNER, INDEX_METHOD, "()" + INDEX_DESC, false);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, OWNER, "layers", LAYERS_DESC);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, INDEX, "remove", "(Ljava/lang/Object;Ljava/util/Map;)V", false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private static void emitClearLayer(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, OWNER, INDEX_METHOD, "()" + INDEX_DESC, false);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, OWNER, "layers", LAYERS_DESC);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, INDEX, "clearLayer",
                "(Ljava/lang/Enum;Ljava/util/Map;)V", false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private static void emitClearAll(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, OWNER, INDEX_METHOD, "()" + INDEX_DESC, false);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, OWNER, "layers", LAYERS_DESC);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, INDEX, "clearAll", "(Ljava/util/Map;)V", false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    private static void hookGetList(final ClassNode node) {
        final MethodNode method = method(node, "getList", "(" + ENUM_DESC + ")" + LIST_DESC);
        final InsnList hook = new InsnList();
        hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
        hook.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, FIELD, INDEX_DESC));
        hook.add(new VarInsnNode(Opcodes.ALOAD, 1));
        hook.add(new VarInsnNode(Opcodes.ALOAD, 0));
        hook.add(new FieldInsnNode(Opcodes.GETFIELD, OWNER, "layers", LAYERS_DESC));
        hook.add(new MethodInsnNode(Opcodes.INVOKESTATIC, INDEX, "flushLayerIfDirtyIfPresent",
                "(" + INDEX_DESC + ENUM_DESC + LAYERS_DESC + ")V", false));
        method.instructions.insert(hook);
    }

    private static void replaceMethod(final ClassNode node, final String name, final String desc,
                                      final Consumer<MethodVisitor> emitter) {
        for (int i = 0; i < node.methods.size(); i++) {
            final MethodNode existing = node.methods.get(i);
            if (!name.equals(existing.name) || !desc.equals(existing.desc)) {
                continue;
            }
            final MethodNode replacement = new MethodNode(existing.access, name, desc, existing.signature, null);
            emitter.accept(replacement);
            node.methods.set(i, replacement);
            return;
        }
    }

    private static boolean hasField(final ClassNode node, final String name) {
        for (final FieldNode field : node.fields) {
            if (name.equals(field.name)) {
                return true;
            }
        }
        return false;
    }

    private static boolean hasMethod(final ClassNode node, final String name, final String desc) {
        return method(node, name, desc) != null;
    }

    private static MethodNode method(final ClassNode node, final String name, final String desc) {
        for (final MethodNode method : node.methods) {
            if (name.equals(method.name) && desc.equals(method.desc)) {
                return method;
            }
        }
        return null;
    }
}
