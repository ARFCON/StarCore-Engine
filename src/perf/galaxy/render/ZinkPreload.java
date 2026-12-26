/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Preloads staged Mesa Zink DLLs only for an explicit Vulkan launch; never loads them in GL mode. */
public final class ZinkPreload {
    private ZinkPreload() { }

    public static boolean isVulkanRequested() {
        String property = System.getProperty("starsector.galaxy.renderBackend", "").trim();
        if ("vulkan".equalsIgnoreCase(property)) {
            return true;
        }
        String env = System.getenv("STARCORE_RENDER_BACKEND");
        if (env != null && "vulkan".equalsIgnoreCase(env.trim())) {
            return true;
        }
        return "zink".equalsIgnoreCase(trim(System.getenv("GALLIUM_DRIVER")))
            && "zink".equalsIgnoreCase(trim(System.getenv("MESA_LOADER_DRIVER_OVERRIDE")));
    }

    /** Must be called from GalaxyAgent.premain before game classes initialize OpenGL. */
    public static String preloadIfRequested() {
        if (!isVulkanRequested()) {
            return "skipped";
        }
        List<Path> dirs = candidateDirs();
        StringBuilder detail = new StringBuilder();
        int loaded = 0;
        for (String name : new String[] { ZinkDriver.GALLIUM_DLL, ZinkDriver.OPENGL_DLL }) {
            Path file = findDll(dirs, name);
            if (file == null) {
                append(detail, "missing=" + name);
                continue;
            }
            try {
                System.load(file.toAbsolutePath().toString());
                loaded++;
                append(detail, "loaded=" + name);
            } catch (Throwable failure) {
                append(detail, "failed=" + name + ":" + failure.getClass().getSimpleName());
            }
        }
        if (detail.length() == 0) {
            append(detail, "no-dll");
        }
        return "loadedCount=" + loaded + " " + detail;
    }

    static List<Path> candidateDirs() {
        Path root = ZinkDriver.defaultGameRoot();
        List<Path> dirs = new ArrayList<>();
        add(dirs, ZinkDriver.defaultTarget(root));
        add(dirs, ZinkDriver.defaultTarget(root).resolve("native/windows"));
        ZinkDriver.Payload payload = ZinkDriver.locatePayload(root);
        if (payload != null) {
            add(dirs, payload.dllDir);
        }
        return dirs;
    }

    private static void add(List<Path> dirs, Path dir) {
        Path normalized = dir.toAbsolutePath().normalize();
        if (!dirs.contains(normalized)) {
            dirs.add(normalized);
        }
    }

    private static Path findDll(List<Path> dirs, String name) {
        for (Path dir : dirs) {
            Path file = dir.resolve(name);
            if (Files.isRegularFile(file)) {
                return file;
            }
        }
        return null;
    }

    private static void append(StringBuilder out, String text) {
        if (out.length() > 0) {
            out.append(';');
        }
        out.append(text);
    }

    private static String trim(String value) {
        return value == null ? "" : value.trim();
    }
}
