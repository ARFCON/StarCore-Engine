package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/** Always-on API-class transformer for CompactStatMap (MutableStat/StatBonus/TempMods). */
public final class CompactStatMapClassTransformer implements ClassFileTransformer {
    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!CompactStatMapTransformer.MUTABLE_STAT.equals(className)
                && !CompactStatMapTransformer.STAT_BONUS.equals(className)
                && !CompactStatMapTransformer.MUTABLE_STAT_WITH_TEMP_MODS.equals(className)) {
            return null;
        }
        try {
            return CompactStatMapTransformer.patch(classfileBuffer);
        } catch (Throwable failure) {
            GalaxyAgent.log("compact stat map patch failed for " + className + ": " + failure);
            return null;
        }
    }
}
