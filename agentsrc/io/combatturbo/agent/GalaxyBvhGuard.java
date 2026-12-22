package io.combatturbo.agent;

import java.io.InputStream;
import java.util.Properties;
import perf.galaxy.agent.GalaxyAgent;
import perf.galaxy.config.GalaxySettings;

/** Certifies Galaxy Kernel's BVH path for wave4 AI without faking the upstream collision-grid status. */
public final class GalaxyBvhGuard {
    private static final String MARKER = "galaxy-bvh-ai-readonly";
    private GalaxyBvhGuard() {
    }

    public static void install() {
        if (!GalaxySettings.getBoolean("wave4BvhCertified", true)) {
            return;
        }
        if (!bvhActive() || !classPresent("perf.galaxy.combat.CollisionGridBvh")) {
            return;
        }
        try {
            boolean replaced = TurboRuntime.replaceWave4RequiredId("collision-grid", MARKER);
            if (!replaced) {
                GalaxyAgent.log("BVH_GUARD fail-closed reason=wave4-required-id-not-found marker=" + MARKER);
                return;
            }
            TurboRuntime.report(MARKER, TurboRuntime.State.APPLIED, "GalaxyKernel", "converter collisionGridBvh active", 0L);
            GalaxyAgent.log("BVH_GUARD certified marker=" + MARKER + " replaced=collision-grid");
        } catch (Throwable failure) {
            // If certification fails, wave4 stays gated rather than running unverified.
            GalaxyAgent.log("BVH_GUARD fail-closed reason=" + failure);
        }
    }

    private static boolean bvhActive() {
        Properties marker = new Properties();
        try (InputStream input = GalaxyBvhGuard.class.getClassLoader().getResourceAsStream("perf/galaxy/converter.info")) {
            if (input != null) {
                marker.load(input);
            }
        } catch (Exception ignored) {
            return false;
        }
        String value = marker.getProperty("collisionGridBvh");
        if (value == null) {
            value = marker.getProperty("collision-grid");
        }
        return value == null ? false : Boolean.parseBoolean(value.trim());
    }

    private static boolean classPresent(String name) {
        try {
            Class.forName(name, false, GalaxyBvhGuard.class.getClassLoader());
            return true;
        } catch (Throwable failure) {
            return false;
        }
    }
}
