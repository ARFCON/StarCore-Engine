package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/** Always-on transformer for starfarer.api.Misc.normalizeAngle; API jar is not converter-patched. */
public final class MiscNormalizeAngleTransformer implements ClassFileTransformer {
    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!"com/fs/starfarer/api/util/Misc".equals(className)) return null;
        try {
            return MiscNormalizeAnglePatcher.patch(classfileBuffer);
        } catch (Throwable failure) {
            GalaxyAgent.log("misc normalizeAngle patch failed: " + failure);
            return null;
        }
    }
}
