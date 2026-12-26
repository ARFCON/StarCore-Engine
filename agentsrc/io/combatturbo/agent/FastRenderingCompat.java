package io.combatturbo.agent;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipFile;

/**
 * Fast Rendering (fr.jar) compatibility policy for the Combat Turbo agent.
 *
 * <p>FR registers non-retransformable transformers while CT 0.9.5 registers PatchEngine as
 * retransformable; the JVM therefore always runs FR first on the tesselator classes and CT sees
 * already-rewritten o0OO/Tesselator/oo0O bytes (incoming transformation drift). FR already
 * supplies its own cachedPolygons bounds cache, so applying CT cache bytecode on top is neither
 * possible nor useful. When FR is launched as a Java agent for this JVM, CT cleanly reports
 * tesselator-bounds-cache as DISABLED with an explicit reason instead of SKIPPED_STRUCTURAL.
 * Detection inspects -javaagent arguments and the launched agent jar, not the classpath: fr.jar
 * can be present on the game classpath/wildcard without actually running FR. Non-FR launches keep
 * the original Wave3Tess patch list unchanged.
 */
final class FastRenderingCompat {
    static final String TESSELATOR_ID = "tesselator-bounds-cache";
    static final String FR_AGENT_ENTRY = "com/genir/renderer/agent/Agent.class";
    static final String DISABLED_REASON =
            "Fast Rendering (fr.jar) rewrites o0OO/Tesselator/oo0O bytecode; CT bounds-cache patch incompatible (FR supplies cachedPolygons)";

    private FastRenderingCompat() {
    }

    static boolean active() {
        try {
            if (activeFromArguments(ManagementFactory.getRuntimeMXBean().getInputArguments())) return true;
        } catch (Throwable ignored) {
            // Fall through to the property set by FR premain when available.
        }
        String version = System.getProperty("fr.version");
        return version != null && !version.isBlank();
    }

    static boolean activeFromArguments(final List<String> arguments) {
        if (arguments == null) return false;
        for (String argument : arguments) {
            if (argument == null || !argument.startsWith("-javaagent:")) continue;
            String spec = argument.substring("-javaagent:".length());
            int equals = spec.indexOf('=');
            String jarSpec = equals < 0 ? spec : spec.substring(0, equals);
            if (jarSpec.isBlank()) continue;
            try {
                Path jar = Path.of(jarSpec);
                if (!jar.isAbsolute()) jar = jar.toAbsolutePath();
                if (!Files.isRegularFile(jar)) continue;
                try (ZipFile zip = new ZipFile(jar.toFile())) {
                    if (zip.getEntry(FR_AGENT_ENTRY) != null) return true;
                }
            } catch (Throwable ignored) {
                // An unreadable or malformed -javaagent spec cannot be FR; keep checking.
            }
        }
        return false;
    }

    static void appendWave3TessPatches(final List<CombatPatch> patches, final boolean frActive) {
        if (!frActive) {
            patches.addAll(Wave3Tess.patches());
            return;
        }
        TurboRuntime.report(TESSELATOR_ID, TurboRuntime.State.DISABLED, DISABLED_REASON, "", 0L);
    }
}
