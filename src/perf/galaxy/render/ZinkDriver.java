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
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Mesa Zink payload validation and transactional opengl32/libgallium staging for render backend B. */
public final class ZinkDriver {
    public static final String OPENGL_DLL = "opengl32.dll";
    public static final String GALLIUM_DLL = "libgallium_wgl.dll";
    public static final String PAYLOAD_PROPERTY = "starsector.galaxy.zinkDir";
    public static final String PAYLOAD_ENV = "STARCORE_ZINK_DIR";
    public static final String TARGET_PROPERTY = "starsector.galaxy.zinkTarget";
    public static final String MANIFEST_PROPERTY = "starsector.galaxy.zinkManifest";
    public static final String VULKAN_LOADER_PROPERTY = "starsector.galaxy.vulkanLoader";
    public static final String MANIFEST_FILE = "zink-staging.properties";
    public static final String BACKUP_DIR = "zink-backup";
    public static final String VULKAN_DATA_DIR = "starcore-data/vulkan";
    private static final int MAX_VISITED_DIRS = 96;

    public static final class Payload {
        public final Path root;
        public final Path dllDir;

        Payload(Path root, Path dllDir) {
            this.root = root;
            this.dllDir = dllDir;
        }
    }

    public static final class Validation {
        public final boolean ok;
        public final Path dllDir;
        public final String reason;
        public final boolean vulkanLoaderPresent;
        public final List<String> files;

        Validation(boolean ok, Path dllDir, String reason, boolean vulkanLoaderPresent, List<String> files) {
            this.ok = ok;
            this.dllDir = dllDir;
            this.reason = reason;
            this.vulkanLoaderPresent = vulkanLoaderPresent;
            this.files = Collections.unmodifiableList(new ArrayList<>(files));
        }
    }

    public static final class StageResult {
        public final boolean ok;
        public final boolean alreadyStaged;
        public final String reason;
        public final List<String> staged;
        public final List<String> backedUp;

        StageResult(boolean ok, boolean alreadyStaged, String reason, List<String> staged, List<String> backedUp) {
            this.ok = ok;
            this.alreadyStaged = alreadyStaged;
            this.reason = reason;
            this.staged = Collections.unmodifiableList(new ArrayList<>(staged));
            this.backedUp = Collections.unmodifiableList(new ArrayList<>(backedUp));
        }
    }

    public static final class RestoreResult {
        public final boolean ok;
        public final boolean alreadyClean;
        public final String reason;
        public final List<String> restored;
        public final int removed;

        RestoreResult(boolean ok, boolean alreadyClean, String reason, List<String> restored, int removed) {
            this.ok = ok;
            this.alreadyClean = alreadyClean;
            this.reason = reason;
            this.restored = Collections.unmodifiableList(new ArrayList<>(restored));
            this.removed = removed;
        }
    }

    private ZinkDriver() { }

    public static Path defaultGameRoot() {
        Path cwd = Paths.get(System.getProperty("user.dir", ".")).toAbsolutePath().normalize();
        Path name = cwd.getFileName();
        if (name != null && "starsector-core".equalsIgnoreCase(name.toString())) {
            return cwd.getParent() == null ? cwd : cwd.getParent();
        }
        if (Files.isDirectory(cwd.resolve("starsector-core"))) {
            return cwd;
        }
        return cwd;
    }

    public static Path defaultTarget(Path gameRoot) {
        String override = System.getProperty(TARGET_PROPERTY);
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override.trim()).toAbsolutePath().normalize();
        }
        Path root = gameRoot == null ? defaultGameRoot() : gameRoot.toAbsolutePath().normalize();
        return root.resolve("starsector-core");
    }

    public static Path defaultBackupDir(Path gameRoot) {
        Path root = gameRoot == null ? defaultGameRoot() : gameRoot.toAbsolutePath().normalize();
        return root.resolve(VULKAN_DATA_DIR).resolve(BACKUP_DIR);
    }

    public static Path defaultManifest(Path gameRoot) {
        String override = System.getProperty(MANIFEST_PROPERTY);
        if (override != null && !override.trim().isEmpty()) {
            return Paths.get(override.trim()).toAbsolutePath().normalize();
        }
        Path root = gameRoot == null ? defaultGameRoot() : gameRoot.toAbsolutePath().normalize();
        return root.resolve(VULKAN_DATA_DIR).resolve(MANIFEST_FILE);
    }

    public static Path vulkanLoaderPath() {
        String override = System.getProperty(VULKAN_LOADER_PROPERTY);
        if (override != null && !override.trim().isEmpty()) {
            Path path = Paths.get(override.trim());
            return Files.isRegularFile(path) ? path : null;
        }
        String systemRoot = System.getenv("SystemRoot");
        if (systemRoot == null || systemRoot.isEmpty()) {
            systemRoot = System.getenv("WINDIR");
        }
        if (systemRoot == null || systemRoot.isEmpty()) {
            systemRoot = "C:/Windows";
        }
        Path loader = Paths.get(systemRoot, "System32", "vulkan-1.dll");
        return Files.isRegularFile(loader) ? loader : null;
    }

    public static Payload locatePayload(Path gameRoot) {
        List<Path> candidates = new ArrayList<>();
        addCandidate(candidates, System.getProperty(PAYLOAD_PROPERTY));
        addCandidate(candidates, System.getenv(PAYLOAD_ENV));
        Path root = gameRoot == null ? defaultGameRoot() : gameRoot.toAbsolutePath().normalize();
        Path base = root.resolve(VULKAN_DATA_DIR);
        addCandidate(candidates, base.resolve("zink"));
        addCandidate(candidates, base.resolve("zink/x64"));
        addCandidate(candidates, base.resolve("mesa"));
        addCandidate(candidates, base.resolve("mesa/x64"));
        addCandidate(candidates, base.resolve("mesa3d-26.3.3-release-msvc"));
        addCandidate(candidates, base.resolve("mesa3d-26.3.3-release-msvc/x64"));
        addCandidate(candidates, base);
        for (Path candidate : candidates) {
            Path dllDir = locateDllDir(candidate);
            if (dllDir != null) {
                return new Payload(candidate, dllDir);
            }
        }
        if (Files.isDirectory(base)) {
            Path dllDir = findDllDirBreadthFirst(base);
            if (dllDir != null) {
                return new Payload(base, dllDir);
            }
        }
        return null;
    }

    private static void addCandidate(List<Path> candidates, String value) {
        if (value == null || value.trim().isEmpty()) {
            return;
        }
        Path path = Paths.get(value.trim()).toAbsolutePath().normalize();
        if (!candidates.contains(path)) {
            candidates.add(path);
        }
    }

    private static void addCandidate(List<Path> candidates, Path value) {
        if (value == null) {
            return;
        }
        Path path = value.toAbsolutePath().normalize();
        if (!candidates.contains(path)) {
            candidates.add(path);
        }
    }

    public static Validation validate(Path payloadRoot) {
        if (payloadRoot == null) {
            return new Validation(false, null, "payload-null", vulkanLoaderPath() != null, List.of());
        }
        Path dllDir = locateDllDir(payloadRoot);
        boolean loader = vulkanLoaderPath() != null;
        if (dllDir == null) {
            return new Validation(false, null, "missing:" + OPENGL_DLL + "," + GALLIUM_DLL, loader, List.of());
        }
        List<String> files = listDlls(dllDir);
        List<String> missing = new ArrayList<>();
        if (!files.contains(OPENGL_DLL)) {
            missing.add(OPENGL_DLL);
        }
        if (!files.contains(GALLIUM_DLL)) {
            missing.add(GALLIUM_DLL);
        }
        if (!missing.isEmpty()) {
            return new Validation(false, dllDir, "missing:" + String.join(",", missing), loader, files);
        }
        return new Validation(true, dllDir, "ok", loader, files);
    }

    public static Path locateDllDir(Path root) {
        if (root == null || !Files.isDirectory(root)) {
            return null;
        }
        if (containsRequired(root)) {
            return root;
        }
        for (String child : new String[] { "x64", "bin", "zink" }) {
            Path candidate = root.resolve(child);
            if (Files.isDirectory(candidate) && containsRequired(candidate)) {
                return candidate;
            }
        }
        for (String child : new String[] { "mesa3d-26.3.3-release-msvc", "mesa", "zink" }) {
            Path candidate = root.resolve(child);
            if (!Files.isDirectory(candidate)) {
                continue;
            }
            Path nested = locateDllDir(candidate);
            if (nested != null) {
                return nested;
            }
        }
        return null;
    }

    private static boolean containsRequired(Path dir) {
        return Files.isRegularFile(dir.resolve(OPENGL_DLL)) && Files.isRegularFile(dir.resolve(GALLIUM_DLL));
    }

    private static Path findDllDirBreadthFirst(Path root) {
        Deque<Path> queue = new ArrayDeque<>();
        queue.add(root);
        int visited = 0;
        while (!queue.isEmpty() && visited < MAX_VISITED_DIRS) {
            Path dir = queue.poll();
            visited++;
            if (containsRequired(dir)) {
                return dir;
            }
            try (DirectoryStream<Path> children = Files.newDirectoryStream(dir)) {
                for (Path child : children) {
                    if (Files.isDirectory(child)) {
                        queue.add(child);
                    }
                }
            } catch (IOException | RuntimeException ignored) {
                // Unreadable subtree cannot contain a valid payload.
            }
        }
        return null;
    }

    private static List<String> listDlls(Path dir) {
        List<String> files = new ArrayList<>();
        try (DirectoryStream<Path> children = Files.newDirectoryStream(dir)) {
            for (Path child : children) {
                if (Files.isRegularFile(child) && child.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".dll")) {
                    files.add(child.getFileName().toString());
                }
            }
        } catch (IOException | RuntimeException ignored) {
            return List.of();
        }
        Collections.sort(files);
        return files;
    }

    public static StageResult stage(Path payloadRoot, Path targetDir, Path backupDir, Path manifestPath) {
        Validation validation = validate(payloadRoot);
        if (!validation.ok) {
            return new StageResult(false, false, validation.reason, List.of(), List.of());
        }
        if (manifestPath != null && Files.isRegularFile(manifestPath)) {
            return new StageResult(true, true, "already-staged", List.of(), List.of());
        }
        if (targetDir == null || !Files.isDirectory(targetDir)) {
            return new StageResult(false, false, "target-missing", List.of(), List.of());
        }
        if (manifestPath == null || backupDir == null) {
            return new StageResult(false, false, "manifest-or-backup-missing", List.of(), List.of());
        }
        List<String> staged = new ArrayList<>();
        List<String> backedUp = new ArrayList<>();
        try {
            Files.createDirectories(backupDir);
            for (String name : new String[] { OPENGL_DLL, GALLIUM_DLL }) {
                stageOne(validation.dllDir, targetDir, backupDir, name, staged, backedUp);
            }
            writeManifest(manifestPath, validation.dllDir, targetDir, backupDir, staged, backedUp);
            return new StageResult(true, false, "ok", staged, backedUp);
        } catch (IOException | RuntimeException failure) {
            rollback(targetDir, backupDir, staged, backedUp);
            try {
                Files.deleteIfExists(manifestPath);
            } catch (IOException ignored) {
                // No manifest should remain after a failed stage.
            }
            return new StageResult(false, false, "stage-failed:" + failure.getClass().getSimpleName() + ":" + failure.getMessage(), List.of(), List.of());
        }
    }

    private static void stageOne(Path dllDir, Path targetDir, Path backupDir, String name,
                                 List<String> staged, List<String> backedUp) throws IOException {
        Path source = dllDir.resolve(name);
        Path destination = safeResolve(targetDir, name);
        if (Files.exists(destination)) {
            Path backup = safeResolve(backupDir, name);
            Files.copy(destination, backup, StandardCopyOption.REPLACE_EXISTING);
            backedUp.add(name);
        }
        copyAtomic(source, destination);
        staged.add(name);
    }

    private static void rollback(Path targetDir, Path backupDir, List<String> staged, List<String> backedUp) {
        for (int i = staged.size() - 1; i >= 0; i--) {
            String name = staged.get(i);
            try {
                Path destination = safeResolve(targetDir, name);
                if (backedUp.contains(name)) {
                    copyAtomic(safeResolve(backupDir, name), destination);
                } else {
                    Files.deleteIfExists(destination);
                }
            } catch (IOException | RuntimeException ignored) {
                // Best-effort rollback; the manifest was never written and the caller reports stage-failed.
            }
        }
    }

    public static RestoreResult restore(Path manifestPath) {
        if (manifestPath == null || !Files.isRegularFile(manifestPath)) {
            return new RestoreResult(true, true, "already-clean", List.of(), 0);
        }
        Map<String, String> manifest;
        try {
            manifest = readManifest(manifestPath);
        } catch (IOException | RuntimeException failure) {
            return new RestoreResult(false, false, "manifest-invalid", List.of(), 0);
        }
        Path target = Paths.get(manifest.getOrDefault("target", ""));
        Path backup = Paths.get(manifest.getOrDefault("backup", ""));
        List<String> files = splitList(manifest.get("files"));
        List<String> backedUp = splitList(manifest.get("backedUp"));
        List<String> restored = new ArrayList<>();
        int removed = 0;
        try {
            for (String name : files) {
                Path destination = safeResolve(target, name);
                if (backedUp.contains(name)) {
                    Path saved = safeResolve(backup, name);
                    if (!Files.isRegularFile(saved)) {
                        return new RestoreResult(false, false, "backup-missing:" + name, List.of(), 0);
                    }
                    copyAtomic(saved, destination);
                    restored.add(name);
                } else {
                    if (Files.deleteIfExists(destination)) {
                        removed++;
                    }
                }
            }
            Files.deleteIfExists(manifestPath);
            return new RestoreResult(true, false, "ok", restored, removed);
        } catch (IOException | RuntimeException failure) {
            return new RestoreResult(false, false, "restore-failed:" + failure.getClass().getSimpleName() + ":" + failure.getMessage(), restored, removed);
        }
    }

    public static boolean isStaged(Path manifestPath) {
        return manifestPath != null && Files.isRegularFile(manifestPath);
    }

    private static Path safeResolve(Path base, String name) throws IOException {
        if (name == null || name.isEmpty() || name.contains("/") || name.contains("\\")) {
            throw new IOException("unsafe manifest file name: " + name);
        }
        Path normalizedBase = base.toAbsolutePath().normalize();
        Path resolved = normalizedBase.resolve(name).normalize();
        if (!resolved.startsWith(normalizedBase)) {
            throw new IOException("path escapes base: " + name);
        }
        return resolved;
    }

    private static void copyAtomic(Path source, Path destination) throws IOException {
        Path parent = destination.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path temp = destination.resolveSibling(destination.getFileName().toString() + ".zink-tmp");
        try {
            Files.copy(source, temp, StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException unsupported) {
                Files.move(temp, destination, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                // Temporary file cleanup is best effort.
            }
        }
    }

    private static void writeManifest(Path manifestPath, Path dllDir, Path targetDir, Path backupDir,
                                      List<String> files, List<String> backedUp) throws IOException {
        Path parent = manifestPath.toAbsolutePath().getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        String text = "payload=" + dllDir + System.lineSeparator()
            + "target=" + targetDir.toAbsolutePath() + System.lineSeparator()
            + "backup=" + backupDir.toAbsolutePath() + System.lineSeparator()
            + "files=" + String.join(",", files) + System.lineSeparator()
            + "backedUp=" + String.join(",", backedUp) + System.lineSeparator();
        Files.writeString(manifestPath, text, StandardCharsets.UTF_8,
            StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE);
    }

    private static Map<String, String> readManifest(Path manifestPath) throws IOException {
        Map<String, String> values = new HashMap<>();
        for (String line : Files.readAllLines(manifestPath, StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (eq > 0) {
                values.put(line.substring(0, eq).trim(), line.substring(eq + 1).trim());
            }
        }
        return values;
    }

    private static List<String> splitList(String value) {
        List<String> items = new ArrayList<>();
        if (value == null || value.trim().isEmpty()) {
            return items;
        }
        for (String item : value.split(",")) {
            String trimmed = item.trim();
            if (!trimmed.isEmpty()) {
                items.add(trimmed);
            }
        }
        return items;
    }
}