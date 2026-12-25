package perf.galaxy.fleet;

import java.io.IOException;
import java.io.InputStream;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Bytecode-only classifier for BaseHullMod subclasses that override advanceInCampaign with a
 * non-empty body (ported from SSOptimizer CampaignHookClassifier; log4j removed). Missing
 * bytecode is treated conservatively as active, matching the original behavior.
 */
public final class CampaignHookClassifier {
    private static final String BASE_HULL_MOD = "com/fs/starfarer/api/combat/BaseHullMod";
    private static final String METHOD_NAME = "advanceInCampaign";
    private static final String METHOD_DESC = "(Lcom/fs/starfarer/api/fleet/FleetMemberAPI;F)V";

    private static final ClassValue<Boolean> ACTIVE = new ClassValue<Boolean>() {
        @Override
        protected Boolean computeValue(final Class<?> type) {
            return Boolean.valueOf(hasNonEmptyOverride(type));
        }
    };

    private CampaignHookClassifier() {
    }

    public static boolean hasShipCampaignAdvance(final Object effect) {
        if (effect == null) {
            return false;
        }
        try {
            return ACTIVE.get(effect.getClass()).booleanValue();
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hook.classifier", failure);
            return true;
        }
    }

    public static boolean hasNonEmptyOverride(final Class<?> type) {
        if (type == null) {
            return true;
        }
        try {
            final ClassLoader loader = type.getClassLoader();
            String current = type.getName().replace('.', '/');
            for (int depth = 0; current != null && depth < 64; depth++) {
                if (BASE_HULL_MOD.equals(current)) {
                    return false;
                }
                if ("java/lang/Object".equals(current)) {
                    return true;
                }
                final byte[] bytes = readClass(loader, current);
                if (bytes == null) {
                    return true;
                }
                final Inspect inspect = inspect(bytes);
                if (inspect.declared) {
                    return inspect.nonEmpty;
                }
                current = inspect.superName;
            }
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hook.classifier", failure);
            return true;
        }
        return true;
    }

    private static Inspect inspect(final byte[] bytes) {
        final Inspect result = new Inspect();
        final ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        result.superName = node.superName;
        for (MethodNode method : node.methods) {
            if (!METHOD_NAME.equals(method.name) || !METHOD_DESC.equals(method.desc)) {
                continue;
            }
            result.declared = true;
            if ((method.access & (Opcodes.ACC_ABSTRACT | Opcodes.ACC_NATIVE)) != 0) {
                result.nonEmpty = true;
                return result;
            }
            for (AbstractInsnNode insn : method.instructions.toArray()) {
                final int opcode = insn.getOpcode();
                if (opcode != -1 && opcode != Opcodes.RETURN && opcode != Opcodes.NOP) {
                    result.nonEmpty = true;
                    return result;
                }
            }
            return result;
        }
        return result;
    }

    private static byte[] readClass(final ClassLoader loader, final String internalName) {
        final String resource = internalName + ".class";
        try {
            final InputStream stream = loader != null
                    ? loader.getResourceAsStream(resource)
                    : ClassLoader.getSystemResourceAsStream(resource);
            if (stream == null) {
                return null;
            }
            try (InputStream in = stream) {
                return in.readAllBytes();
            }
        } catch (IOException | RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hook.classifier.read", failure);
            return null;
        }
    }

    private static final class Inspect {
        String superName;
        boolean declared;
        boolean nonEmpty;
    }
}
