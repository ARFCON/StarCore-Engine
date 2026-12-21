package io.combatturbo.agent;

import java.io.InputStream;
import java.lang.reflect.Field;
import java.util.Properties;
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
            Class<?> wave4 = Class.forName("io.combatturbo.agent.ai.Wave4Ai", true, GalaxyBvhGuard.class.getClassLoader());
            Field requiredField = wave4.getDeclaredField("REQUIRED");
            requiredField.setAccessible(true);
            String[] required = (String[]) requiredField.get(null);
            boolean replaced = false;
            for (int i = 0; i < required.length; i++) {
                if ("collision-grid".equals(required[i])) {
                    required[i] = MARKER;
                    replaced = true;
                }
            }
            if (!replaced) {
                return;
            }
            TurboRuntime.report(MARKER, TurboRuntime.State.APPLIED, "GalaxyKernel", "converter collisionGridBvh active", 0L);
        } catch (Throwable ignored) {
            // If certification fails, wave4 stays gated rather than running unverified.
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
