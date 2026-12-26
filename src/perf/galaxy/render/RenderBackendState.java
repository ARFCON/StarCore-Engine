/*
 * StarCore Engine self-developed Vulkan B (Mesa Zink) module.
 * Copyright (c) 2026 StarCore Engine Contributors (ARFCON / StarCore-Engine).
 * Attribution required when borrowing, copying or adapting this code/design:
 * keep "StarCore Engine / ARFCON" and https://github.com/ARFCON/StarCore-Engine .
 * See docs/VULKAN-ATTRIBUTION.md and the MIT license notice.
 */
package perf.galaxy.render;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Instant;

/** Persistent battle render-backend state (also read by the launcher for restart/fallback). */
public final class RenderBackendState {
    public static final String FILE_NAME = "render-backend";
    public static final String PATH_PROPERTY = "starsector.galaxy.renderBackendStateFile";
    public static final String MODE_VANILLA = "vanilla";
    public static final String MODE_A = "a";
    public static final String MODE_VULKAN = "vulkan";
    public static final String BACKEND_GL = "gl";
    public static final String BACKEND_VULKAN = "vulkan";
    public static final String STATUS_APPLIED = "applied";
    public static final String STATUS_RESTART_REQUIRED = "restart-required";
    public static final String STATUS_FALLBACK = "fallback";

    public static final class Entry {
        public String mode = "";
        public String backend = "";
        public String status = "";
        public String reason = "";
        public String updated = "";
        public String glVendor = "";
        public String glRenderer = "";
        public String glVersion = "";
        public String zinkDir = "";
        public String targetDir = "";
    }

    private RenderBackendState() { }

    public static Path defaultPath() {
        String override = System.getProperty(PATH_PROPERTY);
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override.trim());
        }
        return Paths.get(System.getProperty("user.dir", "."), FILE_NAME);
    }

    public static Entry read() {
        return read(defaultPath());
    }

    public static Entry read(Path path) {
        if (path == null || !Files.isRegularFile(path)) {
            return null;
        }
        try {
            return parse(Files.readString(path, StandardCharsets.UTF_8));
        } catch (IOException | RuntimeException failure) {
            return null;
        }
    }

    public static boolean write(Entry entry) {
        return write(defaultPath(), entry);
    }

    public static boolean write(Path path, Entry entry) {
        if (path == null || entry == null) {
            return false;
        }
        try {
            Path parent = path.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            if (entry.updated == null || entry.updated.trim().isEmpty()) {
                entry.updated = Instant.now().toString();
            }
            Path temp = path.resolveSibling(path.getFileName().toString() + ".tmp");
            Files.writeString(temp, format(entry), StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
            try {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, path, StandardCopyOption.REPLACE_EXISTING);
            }
            return true;
        } catch (IOException | RuntimeException failure) {
            return false;
        }
    }

    static String format(Entry entry) {
        StringBuilder out = new StringBuilder();
        append(out, "mode", entry.mode);
        append(out, "backend", entry.backend);
        append(out, "status", entry.status);
        append(out, "reason", entry.reason);
        append(out, "updated", entry.updated);
        append(out, "glVendor", entry.glVendor);
        append(out, "glRenderer", entry.glRenderer);
        append(out, "glVersion", entry.glVersion);
        append(out, "zinkDir", entry.zinkDir);
        append(out, "targetDir", entry.targetDir);
        return out.toString();
    }

    private static void append(StringBuilder out, String key, String value) {
        out.append(key).append('=').append(clean(value)).append(System.lineSeparator());
    }

    static Entry parse(String text) {
        if (text == null) {
            return null;
        }
        Entry entry = new Entry();
        for (String rawLine : text.split("\\R")) {
            int eq = rawLine.indexOf('=');
            if (eq <= 0) {
                continue;
            }
            String key = rawLine.substring(0, eq).trim();
            String value = rawLine.substring(eq + 1);
            switch (key) {
                case "mode": entry.mode = value; break;
                case "backend": entry.backend = value; break;
                case "status": entry.status = value; break;
                case "reason": entry.reason = value; break;
                case "updated": entry.updated = value; break;
                case "glVendor": entry.glVendor = value; break;
                case "glRenderer": entry.glRenderer = value; break;
                case "glVersion": entry.glVersion = value; break;
                case "zinkDir": entry.zinkDir = value; break;
                case "targetDir": entry.targetDir = value; break;
                default: break;
            }
        }
        return entry;
    }

    private static String clean(String value) {
        return value == null ? "" : value.replace('\r', ' ').replace('\n', ' ');
    }
}
