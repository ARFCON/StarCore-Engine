package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static perf.galaxy.stat.StatMapAsm.*;

/** StatBonusEmitter: bytecode emitter split of CompactStatMapTransformer (behavior identical). */
public final class StatBonusEmitter {
    private StatBonusEmitter() {
    }

    public static void emitStatBonusReadResolve(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusCreateCopy(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, STAT_BONUS);
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, STAT_BONUS, "<init>", "()V", false);
        mv.visitVarInsn(Opcodes.ASTORE, 1);
        final Label done = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, STAT_BONUS, "isUnmodified", "()Z", false);
        mv.visitJumpInsn(Opcodes.IFNE, done);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, STAT_BONUS, "applyMods", "(L" + STAT_BONUS + ";)V", false);
        mv.visitLabel(done);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusEquals(final MethodVisitor mv) {
        mv.visitCode();
        final Label notSame = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitJumpInsn(Opcodes.IF_ACMPNE, notSame);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IRETURN);

        mv.visitLabel(notSame);
        final Label notEqual = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitJumpInsn(Opcodes.IFNULL, notEqual);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Object", "getClass", "()Ljava/lang/Class;", false);
        mv.visitJumpInsn(Opcodes.IF_ACMPNE, notEqual);

        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitTypeInsn(Opcodes.CHECKCAST, STAT_BONUS);
        mv.visitVarInsn(Opcodes.ASTORE, 2);

        emitCompareFloatField(mv, "flatBonus", notEqual);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitJumpInsn(Opcodes.IF_ICMPNE, notEqual);
        emitCompareFloatField(mv, "percentMod", notEqual);
        emitCompareFloatField(mv, "mult", notEqual);

        emitCompareMapField(mv, "flatBonuses", notEqual);
        emitCompareMapField(mv, "multBonuses", notEqual);
        emitCompareMapField(mv, "percentBonuses", notEqual);

        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitInsn(Opcodes.IRETURN);

        mv.visitLabel(notEqual);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitCompareFloatField(final MethodVisitor mv, final String fieldName, final Label notEqual) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, "F");
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Float", "floatToIntBits", "(F)I", false);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, "F");
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/Float", "floatToIntBits", "(F)I", false);
        mv.visitJumpInsn(Opcodes.IF_ICMPNE, notEqual);
    }

    public static void emitCompareMapField(final MethodVisitor mv, final String fieldName, final Label notEqual) {
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, SYNC_MAP_DESC);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, SYNC_MAP_DESC);
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, COMPACT_MAP, "statModsEqual",
                "(" + COMPACT_MAP_DESC + COMPACT_MAP_DESC + ")Z", false);
        mv.visitJumpInsn(Opcodes.IFEQ, notEqual);
    }

    public static void emitStatBonusModify(final MethodVisitor mv, final String fieldName,
                                            final int slot, final String modTypeName, final float neutral) {
        // params: 0=this, 1=source, 2=value, 3=desc; locals: 4=map, 5=existing/created
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, SYNC_MAP_DESC);
        mv.visitVarInsn(Opcodes.ASTORE, 4);

        final Label hasMap = new Label();
        final Label afterLookup = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 4);
        mv.visitJumpInsn(Opcodes.IFNONNULL, hasMap);
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitVarInsn(Opcodes.ASTORE, 5);
        mv.visitJumpInsn(Opcodes.GOTO, afterLookup);

        mv.visitLabel(hasMap);
        mv.visitVarInsn(Opcodes.ALOAD, 4);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, SYNC_MAP, "get", "(" + OBJECT_DESC + ")" + STAT_MOD_DESC, false);
        mv.visitVarInsn(Opcodes.ASTORE, 5);

        mv.visitLabel(afterLookup);
        final Label checkExisting = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitJumpInsn(Opcodes.IFNONNULL, checkExisting);
        mv.visitVarInsn(Opcodes.FLOAD, 2);
        mv.visitInsn(neutral == 0.0F ? Opcodes.FCONST_0 : Opcodes.FCONST_1);
        mv.visitInsn(Opcodes.FCMPL);
        mv.visitJumpInsn(Opcodes.IFNE, checkExisting);
        mv.visitInsn(Opcodes.RETURN);

        mv.visitLabel(checkExisting);
        final Label createNew = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitJumpInsn(Opcodes.IFNULL, createNew);
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_MOD, "value", "F");
        mv.visitVarInsn(Opcodes.FLOAD, 2);
        mv.visitInsn(Opcodes.FCMPL);
        mv.visitJumpInsn(Opcodes.IFNE, createNew);
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitFieldInsn(Opcodes.PUTFIELD, STAT_MOD, "desc", STRING_DESC);
        mv.visitInsn(Opcodes.RETURN);

        mv.visitLabel(createNew);
        mv.visitTypeInsn(Opcodes.NEW, STAT_MOD);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitFieldInsn(Opcodes.GETSTATIC, STAT_MOD_TYPE, modTypeName, STAT_MOD_TYPE_DESC);
        mv.visitVarInsn(Opcodes.FLOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, STAT_MOD, "<init>",
                "(" + STRING_DESC + STAT_MOD_TYPE_DESC + "F" + STRING_DESC + ")V", false);
        mv.visitVarInsn(Opcodes.ASTORE, 5);

        final Label mapReady = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 4);
        mv.visitJumpInsn(Opcodes.IFNONNULL, mapReady);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitIntInsn(Opcodes.BIPUSH, slot);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, STAT_BONUS, "ssoptimizer$createSyncSlot", "(I)" + SYNC_MAP_DESC, false);
        mv.visitVarInsn(Opcodes.ASTORE, 4);

        mv.visitLabel(mapReady);
        mv.visitVarInsn(Opcodes.ALOAD, 4);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, SYNC_MAP, "put",
                "(" + STRING_DESC + STAT_MOD_DESC + ")" + STAT_MOD_DESC, false);
        mv.visitInsn(Opcodes.POP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusModifyAlways(final MethodVisitor mv, final int slot, final String modTypeName) {
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, STAT_MOD);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitFieldInsn(Opcodes.GETSTATIC, STAT_MOD_TYPE, modTypeName, STAT_MOD_TYPE_DESC);
        mv.visitVarInsn(Opcodes.FLOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, STAT_MOD, "<init>",
                "(" + STRING_DESC + STAT_MOD_TYPE_DESC + "F" + STRING_DESC + ")V", false);
        mv.visitVarInsn(Opcodes.ASTORE, 4);

        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitIntInsn(Opcodes.BIPUSH, slot);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, STAT_BONUS, "ssoptimizer$getMapSlot",
                "(IZ)" + COMPACT_MAP_DESC, false);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 4);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "put",
                "(" + STRING_DESC + STAT_MOD_DESC + ")" + STAT_MOD_DESC, false);
        mv.visitInsn(Opcodes.POP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusUnmodifyAll(final MethodVisitor mv) {
        mv.visitCode();
        final Label proceed = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitJumpInsn(Opcodes.IFNE, proceed);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, STAT_BONUS, "isUnmodified", "()Z", false);
        mv.visitJumpInsn(Opcodes.IFEQ, proceed);
        mv.visitInsn(Opcodes.RETURN);

        mv.visitLabel(proceed);
        StatMapEmitterSupport.emitClearIfNonNull(mv, "flatBonuses");
        StatMapEmitterSupport.emitClearIfNonNull(mv, "percentBonuses");
        StatMapEmitterSupport.emitClearIfNonNull(mv, "multBonuses");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusRecompute(final MethodVisitor mv) {
        mv.visitCode();
        StatMapEmitterSupport.emitAggregateToField(mv, STAT_BONUS, "percentBonuses", SYNC_MAP_DESC, "percentMod", "sumValues", 0.0F);
        StatMapEmitterSupport.emitAggregateToField(mv, STAT_BONUS, "flatBonuses", SYNC_MAP_DESC, "flatBonus", "sumValues", 0.0F);
        StatMapEmitterSupport.emitAggregateToField(mv, STAT_BONUS, "multBonuses", SYNC_MAP_DESC, "mult", "multiplyValues", 1.0F);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitFieldInsn(Opcodes.PUTFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusApplyOwner(final MethodVisitor mv) {
        mv.visitCode();
        for (int slot = 0; slot < 3; slot++) {
            mv.visitVarInsn(Opcodes.ALOAD, 0);
            mv.visitIntInsn(Opcodes.BIPUSH, slot);
            mv.visitVarInsn(Opcodes.ALOAD, 1);
            mv.visitTypeInsn(Opcodes.CHECKCAST, OWNER_IFACE);
            mv.visitIntInsn(Opcodes.BIPUSH, slot);
            mv.visitInsn(Opcodes.ICONST_0);
            mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, OWNER_IFACE, "ssoptimizer$getMapSlot",
                    "(IZ)" + COMPACT_MAP_DESC, true);
            mv.visitMethodInsn(Opcodes.INVOKESTATIC, SYNC_MAP, "copyIntoSync",
                    "(" + OWNER_DESC + "I" + COMPACT_MAP_DESC + ")" + SYNC_MAP_DESC, false);
            mv.visitInsn(Opcodes.POP);
        }
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, STAT_BONUS, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusGetMapSlot(final MethodVisitor mv) {
        // params: 0=this, 1=slot, 2=create
        mv.visitCode();
        final Label l0 = new Label();
        final Label l1 = new Label();
        final Label l2 = new Label();
        final Label lDef = new Label();
        mv.visitVarInsn(Opcodes.ILOAD, 1);
        mv.visitTableSwitchInsn(0, 2, lDef, l0, l1, l2);

        emitStatBonusSlotCase(mv, l0, "flatBonuses", 0);
        emitStatBonusSlotCase(mv, l1, "percentBonuses", 1);
        emitStatBonusSlotCase(mv, l2, "multBonuses", 2);

        mv.visitLabel(lDef);
        mv.visitTypeInsn(Opcodes.NEW, "java/lang/IllegalArgumentException");
        mv.visitInsn(Opcodes.DUP);
        mv.visitLdcInsn("Invalid stat bonus slot");
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/IllegalArgumentException", "<init>", "(" + STRING_DESC + ")V", false);
        mv.visitInsn(Opcodes.ATHROW);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitStatBonusSlotCase(final MethodVisitor mv, final Label label,
                                              final String fieldName, final int slot) {
        mv.visitLabel(label);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, SYNC_MAP_DESC);
        mv.visitVarInsn(Opcodes.ASTORE, 3);
        final Label ret = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitJumpInsn(Opcodes.IFNONNULL, ret);
        mv.visitVarInsn(Opcodes.ILOAD, 2);
        mv.visitJumpInsn(Opcodes.IFEQ, ret);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitIntInsn(Opcodes.BIPUSH, slot);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, STAT_BONUS, "ssoptimizer$createSyncSlot", "(I)" + SYNC_MAP_DESC, false);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitLabel(ret);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitInsn(Opcodes.ARETURN);
    }

    public static void emitStatBonusCreateSyncSlot(final MethodVisitor mv) {
        // synchronized private SyncCompactStatModMap ssoptimizer$createSyncSlot(int slot)
        mv.visitCode();
        final Label l0 = new Label();
        final Label l1 = new Label();
        final Label l2 = new Label();
        final Label lDef = new Label();
        mv.visitVarInsn(Opcodes.ILOAD, 1);
        mv.visitTableSwitchInsn(0, 2, lDef, l0, l1, l2);

        emitCreateSyncCase(mv, l0, "flatBonuses");
        emitCreateSyncCase(mv, l1, "percentBonuses");
        emitCreateSyncCase(mv, l2, "multBonuses");

        mv.visitLabel(lDef);
        mv.visitTypeInsn(Opcodes.NEW, "java/lang/IllegalArgumentException");
        mv.visitInsn(Opcodes.DUP);
        mv.visitLdcInsn("Invalid stat bonus slot");
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/IllegalArgumentException", "<init>", "(" + STRING_DESC + ")V", false);
        mv.visitInsn(Opcodes.ATHROW);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitCreateSyncCase(final MethodVisitor mv, final Label label, final String fieldName) {
        mv.visitLabel(label);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, STAT_BONUS, fieldName, SYNC_MAP_DESC);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        final Label ret = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitJumpInsn(Opcodes.IFNONNULL, ret);
        mv.visitTypeInsn(Opcodes.NEW, SYNC_MAP);
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, SYNC_MAP, "<init>", "()V", false);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.SWAP);
        mv.visitFieldInsn(Opcodes.PUTFIELD, STAT_BONUS, fieldName, SYNC_MAP_DESC);
        mv.visitLabel(ret);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitInsn(Opcodes.ARETURN);
    }

}
