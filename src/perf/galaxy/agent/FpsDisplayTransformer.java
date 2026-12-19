package perf.galaxy.agent;

import java.lang.instrument.ClassFileTransformer;
import java.security.ProtectionDomain;

/** Always-on agent transformer for the built-in FPS/idle label (fs.common_obf.jar). */
public final class FpsDisplayTransformer implements ClassFileTransformer {
    private static final String TARGET = "com/fs/graphics/util/A";

    @Override
    public byte[] transform(ClassLoader loader, String className, Class<?> classBeingRedefined,
                            ProtectionDomain protectionDomain, byte[] classfileBuffer) {
        if (!TARGET.equals(className)) {
            return null;
        }
        try {
            byte[] patched = FpsDisplayPatcher.patch(classfileBuffer);
            GalaxyAgent.log(patched == null ? "fps display patch shape not matched" : "fps display patched: all-core idle");
            return patched;
        } catch (Throwable failure) {
            GalaxyAgent.log("fps display patch failed: " + failure);
            return null;
        }
    }
}
