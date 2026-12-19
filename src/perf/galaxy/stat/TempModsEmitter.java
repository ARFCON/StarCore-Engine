package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;

import static perf.galaxy.stat.StatMapAsm.*;

/** TempModsEmitter: bytecode emitter split of CompactStatMapTransformer (behavior identical). */
public final class TempModsEmitter {
    private TempModsEmitter() {
    }

    public static void emitTempModsCtor(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.FLOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKESPECIAL, MUTABLE_STAT, "<init>", "(F)V", false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitTempModsHasMod(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT_WITH_TEMP_MODS, "tempMods", LINKED_HASH_MAP_DESC);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        final Label nonNull = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitJumpInsn(Opcodes.IFNONNULL, nonNull);
        mv.visitInsn(Opcodes.ICONST_0);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitLabel(nonNull);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, LINKED_HASH_MAP, "containsKey", "(" + OBJECT_DESC + ")Z", false);
        mv.visitInsn(Opcodes.IRETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

    public static void emitTempModsRemoveTemporaryMod(final MethodVisitor mv) {
        mv.visitCode();
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitFieldInsn(Opcodes.GETFIELD, MUTABLE_STAT_WITH_TEMP_MODS, "tempMods", LINKED_HASH_MAP_DESC);
        mv.visitVarInsn(Opcodes.ASTORE, 2);
        final Label nonNull = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitJumpInsn(Opcodes.IFNONNULL, nonNull);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitLabel(nonNull);
        mv.visitVarInsn(Opcodes.ALOAD, 2);
        mv.visitVarInsn(Opcodes.ALOAD, 1);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, LINKED_HASH_MAP, "remove", "(" + OBJECT_DESC + ")" + OBJECT_DESC, false);
        mv.visitTypeInsn(Opcodes.CHECKCAST, TEMP_STAT_MOD);
        mv.visitVarInsn(Opcodes.ASTORE, 3);
        final Label found = new Label();
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitJumpInsn(Opcodes.IFNONNULL, found);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitLabel(found);
        mv.visitVarInsn(Opcodes.ALOAD, 0);
        mv.visitVarInsn(Opcodes.ALOAD, 3);
        mv.visitFieldInsn(Opcodes.GETFIELD, TEMP_STAT_MOD, "source", STRING_DESC);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, MUTABLE_STAT_WITH_TEMP_MODS, "unmodify", "(" + STRING_DESC + ")V", false);
        mv.visitInsn(Opcodes.RETURN);
        mv.visitMaxs(0, 0);
        mv.visitEnd();
    }

}
