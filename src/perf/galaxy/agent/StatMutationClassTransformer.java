package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/** Always-on MutableStat generation tracking transformer. */
public final class StatMutationClassTransformer implements ClassFileTransformer {
    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!"com/fs/starfarer/api/combat/MutableStat".equals(className)) return null;
        try {
            return StatMutationPatcher.patch(classfileBuffer);
        } catch (Throwable failure) {
            GalaxyAgent.log("stat mutation patch failed: " + failure);
            return null;
        }
    }
}
