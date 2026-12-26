/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import java.util.Locale;
import java.util.LinkedHashSet;
import java.util.Set;

/** Probes the live OpenGL vendor/renderer to verify that Mesa Zink (Vulkan-backed GL) is active. */
public final class ZinkProbe {
    public static final int GL_VENDOR = 0x1F00;
    public static final int GL_RENDERER = 0x1F01;
    public static final int GL_VERSION = 0x1F02;

    interface GlStringSource {
        String get(int name);
    }

    interface EnvSource {
        String get(String name);
    }

    private static final GlStringSource DEFAULT_GL = ZinkProbe::defaultGlString;
    private static final EnvSource DEFAULT_ENV = System::getenv;
    private static volatile GlStringSource glSource = DEFAULT_GL;
    private static volatile EnvSource envSource = DEFAULT_ENV;

    public static final class Result {
        public final boolean glInfoAvailable;
        public final boolean envZink;
        public final boolean zinkActive;
        public final String vendor;
        public final String renderer;
        public final String version;
        public final String source;
        public final String reason;

        Result(boolean glInfoAvailable, boolean envZink, boolean zinkActive, String vendor,
               String renderer, String version, String source, String reason) {
            this.glInfoAvailable = glInfoAvailable;
            this.envZink = envZink;
            this.zinkActive = zinkActive;
            this.vendor = vendor;
            this.renderer = renderer;
            this.version = version;
            this.source = source;
            this.reason = reason;
        }

        public String describe() {
            return "GL_VENDOR=" + text(vendor)
                + " GL_RENDERER=" + text(renderer)
                + " GL_VERSION=" + text(version)
                + " glInfo=" + glInfoAvailable
                + " zinkActive=" + zinkActive
                + " envZink=" + envZink
                + " source=" + source
                + " reason=" + reason;
        }

        private static String text(String value) {
            return value == null || value.isEmpty() ? "unavailable" : value;
        }
    }

    private ZinkProbe() { }

    public static Result probe() {
        String vendor = normalize(glSource.get(GL_VENDOR));
        String renderer = normalize(glSource.get(GL_RENDERER));
        String version = normalize(glSource.get(GL_VERSION));
        boolean envZink = isZinkEnv(envSource);
        boolean glInfo = vendor != null && renderer != null;
        boolean active = false;
        String reason;
        if (!glInfo) {
            reason = "gl-strings-unavailable";
        } else if (hasZink(renderer) && (hasMesa(vendor) || hasMesa(renderer))) {
            active = true;
            reason = "mesa-zink";
        } else {
            reason = "renderer-not-zink";
        }
        return new Result(glInfo, envZink, active, vendor, renderer, version, glInfo ? "gl" : "gl-unavailable", reason);
    }

    public static boolean isZinkActive() {
        return probe().zinkActive;
    }

    public static String describe() {
        return probe().describe();
    }

    static boolean isZinkEnv(EnvSource env) {
        return "zink".equalsIgnoreCase(trim(env.get("GALLIUM_DRIVER")))
            && "zink".equalsIgnoreCase(trim(env.get("MESA_LOADER_DRIVER_OVERRIDE")));
    }

    static void setSources(GlStringSource gl, EnvSource env) {
        glSource = gl == null ? DEFAULT_GL : gl;
        envSource = env == null ? DEFAULT_ENV : env;
    }

    static void resetSources() {
        glSource = DEFAULT_GL;
        envSource = DEFAULT_ENV;
    }

    private static String defaultGlString(int name) {
        String direct = directGlString(name);
        if (direct != null) return direct;
        for (ClassLoader loader : glLoaders()) {
            try {
                Class<?> gl11 = Class.forName("org.lwjgl.opengl.GL11", false, loader);
                Object value = gl11.getMethod("glGetString", int.class).invoke(null, Integer.valueOf(name));
                if (value != null) return String.valueOf(value);
            } catch (Throwable unavailable) {
                // The game may load LWJGL in its own classloader; try the next visible loader.
            }
        }
        return null;
    }

    private static String directGlString(final int name) {
        try {
            return org.lwjgl.opengl.GL11.glGetString(name);
        } catch (Throwable unavailable) {
            // Headless tests and pre-context probes have no current GL context; fall back to loaders.
            return null;
        }
    }

    private static Set<ClassLoader> glLoaders() {
        LinkedHashSet<ClassLoader> loaders = new LinkedHashSet<ClassLoader>();
        addLoader(loaders, Thread.currentThread().getContextClassLoader());
        addLoader(loaders, ZinkProbe.class.getClassLoader());
        addLoader(loaders, ClassLoader.getSystemClassLoader());
        try {
            Class<?> global = Class.forName("com.fs.starfarer.api.Global");
            Object settings = global.getMethod("getSettings").invoke(null);
            if (settings != null) addLoader(loaders, settings.getClass().getClassLoader());
        } catch (Throwable ignored) {
            // Pure headless tests have no Starsector Global; TCCL/system loaders still work.
        }
        return loaders;
    }

    private static void addLoader(final Set<ClassLoader> loaders, final ClassLoader loader) {
        if (loader != null) loaders.add(loader);
    }

    private static boolean hasZink(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains("zink");
    }

    private static boolean hasMesa(String value) {
        return value != null && value.toLowerCase(Locale.ROOT).contains("mesa");
    }

    private static String normalize(String value) {
        String trimmed = trim(value);
        return trimmed == null || trimmed.isEmpty() ? null : trimmed;
    }

    private static String trim(String value) {
        return value == null ? null : value.trim();
    }
}
