package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static perf.galaxy.stat.StatMapAsm.*;

/** StatMapEmitterSupport: bytecode emitter split of CompactStatMapTransformer (behavior identical). */
public final class StatMapEmitterSupport {
    private StatMapEmitterSupport() {
    }

    public static void emitCopyNullableSlot(final MethodVisitor mv, final String fieldName) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, COMPACT_MAP, "copyIntoNullable",
                "(" + COMPACT_MAP_DESC + COMPACT_MAP_DESC + ")" + COMPACT_MAP_DESC, false);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
    }

    public static void emitCopyFromOwnerSlot(final MethodVisitor mv, final String fieldName, final int slot) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitTypeInsn(Opcodes.CHECKCAST, OWNER_IFACE);
        mv.visitIntInsn(Opcodes.BIPUSH, slot);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, OWNER_IFACE, "ssoptimizer$getMapSlot",
                "(IZ)" + COMPACT_MAP_DESC, true);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, COMPACT_MAP, "copyIntoNullable",
                "(" + COMPACT_MAP_DESC + COMPACT_MAP_DESC + ")" + COMPACT_MAP_DESC, false);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
    }

    public static void emitIsUnmodified(final MethodVisitor mv, final String owner,
                                         final String f1, final String f2, final String f3,
                                         final String fieldDesc) {
        mv.visitCode();
        final Label modified = new Label();
        emitJumpIfNonEmpty(mv, owner, f1, fieldDesc, modified);
        emitJumpIfNonEmpty(mv, owner, f2, fieldDesc, modified);
        emitJumpIfNonEmpty(mv, owner, f3, fieldDesc, modified);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitLabel(modified);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitJumpIfNonEmpty(final MethodVisitor mv, final String owner,
                                           final String fieldName, final String fieldDesc,
                                           final Label nonEmptyLabel) {
        final Label next = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, owner, fieldName, fieldDesc);
        mv.visitInsn(Opcodes.DUP);
        mv.visitJumpInsn(Opcodes.IFNULL, next);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "isEmpty", "()Z", false);
        mv.visitJumpInsn(Opcodes.IFEQ, nonEmptyLabel);
        final Label after = new Label();
        mv.visitJumpInsn(Opcodes.GOTO, after);
        mv.visitLabel(next);
        mv.visitInsn(Opcodes.POP);
        mv.visitLabel(after);
    }

    public static void emitGetMapView(final MethodVisitor mv, final int slot) {
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, VIEW_MAP);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitIntInsn(Opcodes.BIPUSH, slot);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, VIEW_MAP, "<init>", "(" + OWNER_DESC + "I)V", false);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitGetStatMod(final MethodVisitor mv, final String owner,
                                       final String fieldName, final String fieldDesc) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, owner, fieldName, fieldDesc);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        final Label nonNull = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitJumpInsn(Opcodes.IFNONNULL, nonNull);
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitLabel(nonNull);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "get", "(" + OBJECT_DESC + ")" + STAT_MOD_DESC, false);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitUnmodifyBySourceAll(final MethodVisitor mv, final String owner,
                                                final String flatField, final String pctField, final String multField,
                                                final String fieldDesc) {
        mv.visitCode();
        emitRemoveAndMarkDirty(mv, owner, flatField, fieldDesc, 0.0F);
        emitRemoveAndMarkDirty(mv, owner, pctField, fieldDesc, 0.0F);
        emitRemoveAndMarkDirty(mv, owner, multField, fieldDesc, 1.0F);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitUnmodifySingle(final MethodVisitor mv, final String owner,
                                           final String fieldName, final String fieldDesc,
                                           final float neutral) {
        mv.visitCode();
        emitRemoveAndMarkDirty(mv, owner, fieldName, fieldDesc, neutral);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitRemoveAndMarkDirty(final MethodVisitor mv, final String owner,
                                               final String fieldName, final String fieldDesc,
                                               final float neutral) {
        final Label skip = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, owner, fieldName, fieldDesc);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitJumpInsn(Opcodes.IFNULL, skip);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "isEmpty", "()Z", false);
        mv.visitJumpInsn(Opcodes.IFNE, skip);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "remove", "(" + OBJECT_DESC + ")" + STAT_MOD_DESC, false);
        mv.visitVarInsn(Opcodes.ASTORE, 3);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitJumpInsn(Opcodes.IFNULL, skip);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_MOD, "value", "F");
        mv.visitInsn(neutral == 0.0F ? Opcodes.FCONST_0 : Opcodes.FCONST_1);
        mv.visitInsn(Opcodes.FCMPL);
        mv.visitJumpInsn(Opcodes.IFEQ, skip);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, owner, "needsRecompute", "Z");
        mv.visitLabel(skip);
    }

    public static void emitAggregateToField(final MethodVisitor mv, final String owner,
                                             final String mapField, final String mapDesc,
                                             final String floatField, final String aggMethod,
                                             final float emptyValue) {
        final Label nonNull = new Label();
        final Label store = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, owner, mapField, mapDesc);
        mv.visitInsn(Opcodes.DUP);
        mv.visitJumpInsn(Opcodes.IFNONNULL, nonNull);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(emptyValue == 0.0F ? Opcodes.FCONST_0 : Opcodes.FCONST_1);
        mv.visitJumpInsn(Opcodes.GOTO, store);
        mv.visitLabel(nonNull);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, aggMethod, "()F", false);
        mv.visitLabel(store);
        mv.visitFieldInsn(Opcodes.PUTFIELD, owner, floatField, "F");
    }

    public static void emitMarkDirty(final MethodVisitor mv, final String owner) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, owner, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitClearIfNonNull(final MethodVisitor mv, final String fieldName) {
        final Label skip = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, SYNC_MAP_DESC);
        mv.visitInsn(Opcodes.DUP);
        mv.visitJumpInsn(Opcodes.IFNULL, skip);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, SYNC_MAP, "clear", "()V", false);
        final Label after = new Label();
        mv.visitJumpInsn(Opcodes.GOTO, after);
        mv.visitLabel(skip);
        mv.visitInsn(Opcodes.POP);
        mv.visitLabel(after);
    }

}
