package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/** Always-on FleetData membership-version transformer. */
public final class FleetMembershipVersionTransformer implements ClassFileTransformer {
    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!"com/fs/starfarer/campaign/fleet/FleetData".equals(className)) return null;
        try {
            return FleetMembershipVersionPatcher.patch(classfileBuffer);
        } catch (Throwable failure) {
            GalaxyAgent.log("fleet membership version patch failed: " + failure);
            return null;
        }
    }
}
