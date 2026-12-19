package perf.galaxy.agent;

import perf.galaxy.stat.MutableStatEmitter;
import perf.galaxy.stat.StatBonusEmitter;
import perf.galaxy.stat.StatMapEmitterSupport;
import perf.galaxy.stat.StatMapAsm;
import perf.galaxy.stat.TempModsEmitter;

import static perf.galaxy.stat.StatMapAsm.*;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */


import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Label;
import org.objectweb.asm.MethodVisitor;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodNode;

import java.util.HashMap;
import java.util.Map;

/**
 * 将 {@code MutableStat} 与 {@code StatBonus} 内部的 {@code LinkedHashMap} 字段替换为紧凑有序映射
 * （{@code CompactStatModMap} / {@code SyncCompactStatModMap}），消除空表提前分配并在重算路径直接聚合，
 * 同时为 {@code MutableStatWithTempMods} 取消构造期空 {@code tempMods} 预分配。
 * 由于需要修改原版私有字段描述符并统一改写所有内部方法与桥接接口，Mixin 无法表达，故使用 ASM 处理器。
 */
public final class CompactStatMapTransformer {
    public static final String MUTABLE_STAT = StatMapAsm.MUTABLE_STAT;
    public static final String STAT_BONUS = StatMapAsm.STAT_BONUS;
    public static final String MUTABLE_STAT_WITH_TEMP_MODS = StatMapAsm.MUTABLE_STAT_WITH_TEMP_MODS;
    public static byte[] patch(final byte[] classfileBuffer) {
        final ClassReader reader = new ClassReader(classfileBuffer);
        final String className = reader.getClassName();
        if (!MUTABLE_STAT.equals(className)
                && !STAT_BONUS.equals(className)
                && !MUTABLE_STAT_WITH_TEMP_MODS.equals(className)) {
            return null;
        }

        final ClassNode classNode = new ClassNode();
        reader.accept(classNode, 0);

        final boolean modified;
        if (MUTABLE_STAT.equals(className)) {
            modified = transformMutableStat(classNode);
        } else if (STAT_BONUS.equals(className)) {
            modified = transformStatBonus(classNode);
        } else {
            modified = transformMutableStatWithTempMods(classNode);
        }
        if (!modified) {
            return null;
        }

        final ClassWriter writer = new ClassWriter(ClassWriter.COMPUTE_FRAMES) {
            @Override
            protected String getCommonSuperClass(final String type1, final String type2) {
                if (type1.equals(type2)) {
                    return type1;
                }
                if ((COMPACT_MAP.equals(type1) && SYNC_MAP.equals(type2))
                        || (SYNC_MAP.equals(type1) && COMPACT_MAP.equals(type2))) {
                    return COMPACT_MAP;
                }
                return "java/lang/Object";
            }
        };
        classNode.accept(writer);
        return writer.toByteArray();
    }

    private static boolean transformMutableStat(final ClassNode cn) {
        final Map<String, FieldNode> fields = indexFields(cn);
        if (!hasLinkedMapField(fields, "flatMods")
                || !hasLinkedMapField(fields, "percentMods")
                || !hasLinkedMapField(fields, "multMods")) {
            return false;
        }

        if (!cn.interfaces.contains(OWNER_IFACE)) {
            cn.interfaces.add(OWNER_IFACE);
        }
        rewriteFieldType(fields.get("flatMods"), COMPACT_MAP_DESC, false);
        rewriteFieldType(fields.get("percentMods"), COMPACT_MAP_DESC, false);
        rewriteFieldType(fields.get("multMods"), COMPACT_MAP_DESC, false);

        final Map<String, MethodNode> methods = indexMethods(cn);
        replaceMethod(methods, "readResolve", "()Ljava/lang/Object;", MutableStatEmitter::emitMutableStatReadResolve);
        replaceMethod(methods, "createCopy", "()L" + MUTABLE_STAT + ";", MutableStatEmitter::emitMutableStatCreateCopy);
        replaceMethod(methods, "applyMods", "(L" + MUTABLE_STAT + ";)V", MutableStatEmitter::emitMutableStatApplyMutableStat);
        replaceMethod(methods, "applyMods", "(L" + STAT_BONUS + ";)V", MutableStatEmitter::emitMutableStatApplyStatBonus);
        replaceMethod(methods, "isUnmodified", "()Z", mv -> StatMapEmitterSupport.emitIsUnmodified(mv, MUTABLE_STAT, "flatMods", "multMods", "percentMods", COMPACT_MAP_DESC));
        replaceMethod(methods, "getFlatMods", "()" + HASH_MAP_DESC, mv -> StatMapEmitterSupport.emitGetMapView(mv, 0));
        replaceMethod(methods, "getPercentMods", "()" + HASH_MAP_DESC, mv -> StatMapEmitterSupport.emitGetMapView(mv, 1));
        replaceMethod(methods, "getMultMods", "()" + HASH_MAP_DESC, mv -> StatMapEmitterSupport.emitGetMapView(mv, 2));
        replaceMethod(methods, "getFlatStatMod", "(" + STRING_DESC + ")" + STAT_MOD_DESC,
                mv -> StatMapEmitterSupport.emitGetStatMod(mv, MUTABLE_STAT, "flatMods", COMPACT_MAP_DESC));
        replaceMethod(methods, "getPercentStatMod", "(" + STRING_DESC + ")" + STAT_MOD_DESC,
                mv -> StatMapEmitterSupport.emitGetStatMod(mv, MUTABLE_STAT, "percentMods", COMPACT_MAP_DESC));
        replaceMethod(methods, "getMultStatMod", "(" + STRING_DESC + ")" + STAT_MOD_DESC,
                mv -> StatMapEmitterSupport.emitGetStatMod(mv, MUTABLE_STAT, "multMods", COMPACT_MAP_DESC));
        replaceMethod(methods, "modifyFlat", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> MutableStatEmitter.emitMutableStatModify(mv, "flatMods", "FLAT", 0.0F));
        replaceMethod(methods, "modifyPercent", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> MutableStatEmitter.emitMutableStatModify(mv, "percentMods", "PERCENT", 0.0F));
        replaceMethod(methods, "modifyMult", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> MutableStatEmitter.emitMutableStatModify(mv, "multMods", "MULT", 1.0F));
        replaceMethod(methods, "modifyFlatAlways", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> MutableStatEmitter.emitMutableStatModifyAlways(mv, "flatMods", "FLAT"));
        replaceMethod(methods, "modifyPercentAlways", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> MutableStatEmitter.emitMutableStatModifyAlways(mv, "percentMods", "PERCENT"));
        replaceMethod(methods, "modifyMultAlways", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> MutableStatEmitter.emitMutableStatModifyAlways(mv, "multMods", "MULT"));
        replaceMethod(methods, "unmodify", "()V", MutableStatEmitter::emitMutableStatUnmodifyAll);
        replaceMethod(methods, "unmodify", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifyBySourceAll(mv, MUTABLE_STAT, "flatMods", "percentMods", "multMods", COMPACT_MAP_DESC));
        replaceMethod(methods, "unmodifyFlat", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifySingle(mv, MUTABLE_STAT, "flatMods", COMPACT_MAP_DESC, 0.0F));
        replaceMethod(methods, "unmodifyPercent", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifySingle(mv, MUTABLE_STAT, "percentMods", COMPACT_MAP_DESC, 0.0F));
        replaceMethod(methods, "unmodifyMult", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifySingle(mv, MUTABLE_STAT, "multMods", COMPACT_MAP_DESC, 1.0F));
        replaceMethod(methods, "recompute", "()V", MutableStatEmitter::emitMutableStatRecompute);
        replaceMethod(methods, "computeMultMod", "()F", MutableStatEmitter::emitMutableStatComputeMultMod);

        addMethod(cn, Opcodes.ACC_PUBLIC, "ssoptimizer$getMapSlot", "(IZ)" + COMPACT_MAP_DESC,
                MutableStatEmitter::emitMutableStatGetMapSlot);
        addMethod(cn, Opcodes.ACC_PUBLIC, "ssoptimizer$markDirtyFromMapView", "()V",
                MutableStatEmitter::emitMutableStatMarkDirty);
        return true;
    }

    private static boolean transformStatBonus(final ClassNode cn) {
        final Map<String, FieldNode> fields = indexFields(cn);
        if (!hasLinkedMapField(fields, "flatBonuses")
                || !hasLinkedMapField(fields, "percentBonuses")
                || !hasLinkedMapField(fields, "multBonuses")) {
            return false;
        }

        if (!cn.interfaces.contains(OWNER_IFACE)) {
            cn.interfaces.add(OWNER_IFACE);
        }
        rewriteFieldType(fields.get("flatBonuses"), SYNC_MAP_DESC, true);
        rewriteFieldType(fields.get("percentBonuses"), SYNC_MAP_DESC, true);
        rewriteFieldType(fields.get("multBonuses"), SYNC_MAP_DESC, true);

        final Map<String, MethodNode> methods = indexMethods(cn);
        replaceMethod(methods, "readResolve", "()Ljava/lang/Object;", StatBonusEmitter::emitStatBonusReadResolve);
        replaceMethod(methods, "equals", "(" + OBJECT_DESC + ")Z", StatBonusEmitter::emitStatBonusEquals);
        replaceMethod(methods, "createCopy", "()L" + STAT_BONUS + ";", StatBonusEmitter::emitStatBonusCreateCopy);
        replaceMethod(methods, "isUnmodified", "()Z",
                mv -> StatMapEmitterSupport.emitIsUnmodified(mv, STAT_BONUS, "flatBonuses", "multBonuses", "percentBonuses", SYNC_MAP_DESC));
        replaceMethod(methods, "getFlatBonuses", "()" + HASH_MAP_DESC, mv -> StatMapEmitterSupport.emitGetMapView(mv, 0));
        replaceMethod(methods, "getPercentBonuses", "()" + HASH_MAP_DESC, mv -> StatMapEmitterSupport.emitGetMapView(mv, 1));
        replaceMethod(methods, "getMultBonuses", "()" + HASH_MAP_DESC, mv -> StatMapEmitterSupport.emitGetMapView(mv, 2));
        replaceMethod(methods, "getFlatBonus", "(" + STRING_DESC + ")" + STAT_MOD_DESC,
                mv -> StatMapEmitterSupport.emitGetStatMod(mv, STAT_BONUS, "flatBonuses", SYNC_MAP_DESC));
        replaceMethod(methods, "getPercentBonus", "(" + STRING_DESC + ")" + STAT_MOD_DESC,
                mv -> StatMapEmitterSupport.emitGetStatMod(mv, STAT_BONUS, "percentBonuses", SYNC_MAP_DESC));
        replaceMethod(methods, "getMultBonus", "(" + STRING_DESC + ")" + STAT_MOD_DESC,
                mv -> StatMapEmitterSupport.emitGetStatMod(mv, STAT_BONUS, "multBonuses", SYNC_MAP_DESC));
        replaceMethod(methods, "modifyFlat", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> StatBonusEmitter.emitStatBonusModify(mv, "flatBonuses", 0, "FLAT", 0.0F));
        replaceMethod(methods, "modifyPercent", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> StatBonusEmitter.emitStatBonusModify(mv, "percentBonuses", 1, "PERCENT", 0.0F));
        replaceMethod(methods, "modifyMult", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> StatBonusEmitter.emitStatBonusModify(mv, "multBonuses", 2, "MULT", 1.0F));
        replaceMethod(methods, "modifyFlatAlways", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> StatBonusEmitter.emitStatBonusModifyAlways(mv, 0, "FLAT"));
        replaceMethod(methods, "modifyPercentAlways", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> StatBonusEmitter.emitStatBonusModifyAlways(mv, 1, "PERCENT"));
        replaceMethod(methods, "modifyMultAlways", "(" + STRING_DESC + "F" + STRING_DESC + ")V",
                mv -> StatBonusEmitter.emitStatBonusModifyAlways(mv, 2, "MULT"));
        replaceMethod(methods, "unmodify", "()V", StatBonusEmitter::emitStatBonusUnmodifyAll);
        replaceMethod(methods, "unmodify", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifyBySourceAll(mv, STAT_BONUS, "flatBonuses", "percentBonuses", "multBonuses", SYNC_MAP_DESC));
        replaceMethod(methods, "unmodifyFlat", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifySingle(mv, STAT_BONUS, "flatBonuses", SYNC_MAP_DESC, 0.0F));
        replaceMethod(methods, "unmodifyPercent", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifySingle(mv, STAT_BONUS, "percentBonuses", SYNC_MAP_DESC, 0.0F));
        replaceMethod(methods, "unmodifyMult", "(" + STRING_DESC + ")V",
                mv -> StatMapEmitterSupport.emitUnmodifySingle(mv, STAT_BONUS, "multBonuses", SYNC_MAP_DESC, 1.0F));
        replaceMethod(methods, "recompute", "()V", StatBonusEmitter::emitStatBonusRecompute);
        replaceMethod(methods, "applyMods", "(L" + MUTABLE_STAT + ";)V", StatBonusEmitter::emitStatBonusApplyOwner);
        replaceMethod(methods, "applyMods", "(L" + STAT_BONUS + ";)V", StatBonusEmitter::emitStatBonusApplyOwner);

        addMethod(cn, Opcodes.ACC_PUBLIC, "ssoptimizer$getMapSlot", "(IZ)" + COMPACT_MAP_DESC,
                StatBonusEmitter::emitStatBonusGetMapSlot);
        addMethod(cn, Opcodes.ACC_PRIVATE | Opcodes.ACC_SYNCHRONIZED, "ssoptimizer$createSyncSlot", "(I)" + SYNC_MAP_DESC,
                StatBonusEmitter::emitStatBonusCreateSyncSlot);
        addMethod(cn, Opcodes.ACC_PUBLIC, "ssoptimizer$markDirtyFromMapView", "()V",
                mv -> StatMapEmitterSupport.emitMarkDirty(mv, STAT_BONUS));
        return true;
    }

    private static boolean transformMutableStatWithTempMods(final ClassNode cn) {
        final Map<String, FieldNode> fields = indexFields(cn);
        if (!hasLinkedMapField(fields, "tempMods")) {
            return false;
        }
        final Map<String, MethodNode> methods = indexMethods(cn);
        replaceMethod(methods, "<init>", "(F)V", TempModsEmitter::emitTempModsCtor);
        replaceMethod(methods, "hasMod", "(" + STRING_DESC + ")Z", TempModsEmitter::emitTempModsHasMod);
        replaceMethod(methods, "removeTemporaryMod", "(" + STRING_DESC + ")V",
                TempModsEmitter::emitTempModsRemoveTemporaryMod);
        return true;
    }










































    private static Map<String, FieldNode> indexFields(final ClassNode cn) {
        final Map<String, FieldNode> map = new HashMap<>();
        for (final FieldNode fn : cn.fields) {
            map.put(fn.name, fn);
        }
        return map;
    }

    private static Map<String, MethodNode> indexMethods(final ClassNode cn) {
        final Map<String, MethodNode> map = new HashMap<>();
        for (final MethodNode mn : cn.methods) {
            map.put(mn.name + mn.desc, mn);
        }
        return map;
    }

    private static boolean hasLinkedMapField(final Map<String, FieldNode> fields, final String name) {
        final FieldNode fn = fields.get(name);
        return fn != null && LINKED_HASH_MAP_DESC.equals(fn.desc);
    }

    private static void rewriteFieldType(final FieldNode fn, final String newDesc, final boolean makeVolatile) {
        fn.desc = newDesc;
        fn.signature = null;
        if (makeVolatile) {
            fn.access |= Opcodes.ACC_VOLATILE;
        }
    }

    @FunctionalInterface
    private interface MethodBodyEmitter {
        void emit(MethodVisitor mv);
    }

    private static void replaceMethod(final Map<String, MethodNode> methods, final String name,
                                      final String desc, final MethodBodyEmitter emitter) {
        final MethodNode mn = methods.get(name + desc);
        if (mn == null) {
            throw new IllegalStateException("目标方法缺失: " + name + desc);
        }
        mn.instructions.clear();
        if (mn.tryCatchBlocks != null) {
            mn.tryCatchBlocks.clear();
        }
        if (mn.localVariables != null) {
            mn.localVariables.clear();
        }
        emitter.emit(mn);
    }

    private static void addMethod(final ClassNode cn, final int access, final String name,
                                  final String desc, final MethodBodyEmitter emitter) {
        cn.methods.removeIf(m -> m.name.equals(name) && m.desc.equals(desc));
        final MethodNode mn = new MethodNode(access, name, desc, null, null);
        emitter.emit(mn);
        cn.methods.add(mn);
    }
}
