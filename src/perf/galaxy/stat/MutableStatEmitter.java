package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static perf.galaxy.stat.StatMapAsm.*;

/** MutableStatEmitter: bytecode emitter split of CompactStatMapTransformer (behavior identical). */
public final class MutableStatEmitter {
    private MutableStatEmitter() {
    }

    public static void emitMutableStatReadResolve(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.FCONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "mult", "F");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatCreateCopy(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitTypeInsn(Opcodes.NEW, MUTABLE_STAT);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, MUTABLE_STAT, "getBaseValue", "()F", false);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, MUTABLE_STAT, "<init>", "(F)V", false);
        mv.visitVarInsn(Opcodes.ASTORE, 1);
        final Label done = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, MUTABLE_STAT, "isUnmodified", "()Z", false);
        mv.visitJumpInsn(Opcodes.IFNE, done);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, MUTABLE_STAT, "applyMods", "(L" + MUTABLE_STAT + ";)V", false);
        mv.visitLabel(done);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitInsn(Opcodes.ARETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatApplyMutableStat(final MethodVisitor mv) {
        mv.visitCode();
        StatMapEmitterSupport.emitCopyNullableSlot(mv, "flatMods");
        StatMapEmitterSupport.emitCopyNullableSlot(mv, "percentMods");
        StatMapEmitterSupport.emitCopyNullableSlot(mv, "multMods");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatApplyStatBonus(final MethodVisitor mv) {
        mv.visitCode();
        StatMapEmitterSupport.emitCopyFromOwnerSlot(mv, "flatMods", 0);
        StatMapEmitterSupport.emitCopyFromOwnerSlot(mv, "percentMods", 1);
        StatMapEmitterSupport.emitCopyFromOwnerSlot(mv, "multMods", 2);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatModify(final MethodVisitor mv, final String fieldName,
                                              final String modTypeName, final float neutral) {
        // params: 0=this, 1=source, 2=value, 3=desc; locals: 4=map, 5=existing/created
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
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
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "get", "(" + OBJECT_DESC + ")" + STAT_MOD_DESC, false);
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
        mv.visitTypeInsn(Opcodes.NEW, COMPACT_MAP);
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, COMPACT_MAP, "<init>", "()V", false);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ASTORE, 4);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.SWAP);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);

        mv.visitLabel(mapReady);
        mv.visitVarInsn(Opcodes.ALOAD, 4);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "put",
                "(" + STRING_DESC + STAT_MOD_DESC + ")" + STAT_MOD_DESC, false);
        mv.visitInsn(Opcodes.POP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatModifyAlways(final MethodVisitor mv, final String fieldName,
                                                    final String modTypeName) {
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
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
        mv.visitVarInsn(Opcodes.ASTORE, 5);
        final Label mapReady = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitJumpInsn(Opcodes.IFNONNULL, mapReady);
        mv.visitTypeInsn(Opcodes.NEW, COMPACT_MAP);
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, COMPACT_MAP, "<init>", "()V", false);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ASTORE, 5);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.SWAP);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);

        mv.visitLabel(mapReady);
        mv.visitVarInsn(Opcodes.ALOAD, 5);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitVarInsn(Opcodes.ALOAD, 4);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "put",
                "(" + STRING_DESC + STAT_MOD_DESC + ")" + STAT_MOD_DESC, false);
        mv.visitInsn(Opcodes.POP);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatUnmodifyAll(final MethodVisitor mv) {
        mv.visitCode();
        final Label proceed = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitJumpInsn(Opcodes.IFNE, proceed);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, MUTABLE_STAT, "isUnmodified", "()Z", false);
        mv.visitJumpInsn(Opcodes.IFEQ, proceed);
        mv.visitInsn(Opcodes.RETURN);

        mv.visitLabel(proceed);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "flatMods", COMPACT_MAP_DESC);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "percentMods", COMPACT_MAP_DESC);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ACONST_NULL);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "multMods", COMPACT_MAP_DESC);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatRecompute(final MethodVisitor mv) {
        mv.visitCode();
        StatMapEmitterSupport.emitAggregateToField(mv, MUTABLE_STAT, "percentMods", COMPACT_MAP_DESC, "percentMod", "sumValues", 0.0F);
        StatMapEmitterSupport.emitAggregateToField(mv, MUTABLE_STAT, "flatMods", COMPACT_MAP_DESC, "flatMod", "sumValues", 0.0F);
        StatMapEmitterSupport.emitAggregateToField(mv, MUTABLE_STAT, "multMods", COMPACT_MAP_DESC, "mult", "multiplyValues", 1.0F);

        // modified = (base + base * percentMod / 100.0f + flatMod) * mult
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, "base", "F");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, "base", "F");
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, "percentMod", "F");
        mv.visitInsn(Opcodes.FMUL);
        mv.visitLdcInsn(100.0F);
        mv.visitInsn(Opcodes.FDIV);
        mv.visitInsn(Opcodes.FADD);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, "flatMod", "F");
        mv.visitInsn(Opcodes.FADD);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, "mult", "F");
        mv.visitInsn(Opcodes.FMUL);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "modified", "F");

        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatComputeMultMod(final MethodVisitor mv) {
        mv.visitCode();
        final Label nonNull = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, "multMods", COMPACT_MAP_DESC);
        mv.visitInsn(Opcodes.DUP);
        mv.visitJumpInsn(Opcodes.IFNONNULL, nonNull);
        mv.visitInsn(Opcodes.POP);
        mv.visitInsn(Opcodes.FCONST_1);
        mv.visitInsn(Opcodes.FRETURN);
        mv.visitLabel(nonNull);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, COMPACT_MAP, "multiplyValues", "()F", false);
        mv.visitInsn(Opcodes.FRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatGetMapSlot(final MethodVisitor mv) {
        // params: 0=this, 1=slot, 2=create
        mv.visitCode();
        final Label l0 = new Label();
        final Label l1 = new Label();
        final Label l2 = new Label();
        final Label lDef = new Label();
        mv.visitVarInsn(Opcodes.ILOAD, 1);
        mv.visitTableSwitchInsn(0, 2, lDef, l0, l1, l2);

        emitMutableStatSlotCase(mv, l0, "flatMods");
        emitMutableStatSlotCase(mv, l1, "percentMods");
        emitMutableStatSlotCase(mv, l2, "multMods");

        mv.visitLabel(lDef);
        mv.visitTypeInsn(Opcodes.NEW, "java/lang/IllegalArgumentException");
        mv.visitInsn(Opcodes.DUP);
        mv.visitLdcInsn("Invalid stat map slot");
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/IllegalArgumentException", "<init>", "(" + STRING_DESC + ")V", false);
        mv.visitInsn(Opcodes.ATHROW);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitMutableStatSlotCase(final MethodVisitor mv, final Label label, final String fieldName) {
        mv.visitLabel(label);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
        mv.visitVarInsn(Opcodes.ASTORE, 3);
        final Label ret = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitJumpInsn(Opcodes.IFNONNULL, ret);
        mv.visitVarInsn(Opcodes.ILOAD, 2);
        mv.visitJumpInsn(Opcodes.IFEQ, ret);
        mv.visitTypeInsn(Opcodes.NEW, COMPACT_MAP);
        mv.visitInsn(Opcodes.DUP);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, COMPACT_MAP, "<init>", "()V", false);
        mv.visitInsn(Opcodes.DUP);
        mv.visitVarInsn(Opcodes.ASTORE, 3);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.SWAP);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, fieldName, COMPACT_MAP_DESC);
        mv.visitLabel(ret);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitInsn(Opcodes.ARETURN);
    }

    public static void emitMutableStatMarkDirty(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitInsn(Opcodes.ICONST_1);
        mv.visitFieldInsn(Opcodes.PUTFIELD, MUTABLE_STAT, "needsRecompute", "Z");
        final Label done = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitTypeInsn(Opcodes.INSTANCEOF, MUTATION_BRIDGE_IFACE);
        mv.visitJumpInsn(Opcodes.IFEQ, done);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitTypeInsn(Opcodes.CHECKCAST, MUTATION_BRIDGE_IFACE);
        mv.visitMethodInsn(Opcodes.INVOKEINTERFACE, MUTATION_BRIDGE_IFACE,
                "ssoptimizer$markMutatedFromExternal", "()V", true);
        mv.visitLabel(done);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

}
