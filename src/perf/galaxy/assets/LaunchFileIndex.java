package perf.galaxy.assets;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

/**
 * Content-hash launch file index with incremental refresh, persisted in AssetCacheStore.
 * Startup path only calls loadReady() (cache read, no filesystem scan); refresh/warmAsync run offline or in background.
 */
public final class LaunchFileIndex {
    public static final String KIND = "index";
    public static final String KEY = "launch-files-v1";
    public static final String SCHEMA = "1";

    /** Scope + extensions define the cache identity; changing either invalidates the ready cache. */
    public static final class Scope {
        private final List<String> roots;
        private final Set<String> extensions;
        private final long maxFileBytes;
        private final String id;

        public Scope(Collection<String> roots, Collection<String> extensions, long maxFileBytes) {
            if (roots == null || roots.isEmpty() || extensions == null || extensions.isEmpty() || maxFileBytes <= 0) {
                throw new IllegalArgumentException("invalid launch index scope");
            }
            List<String> cleanRoots = new ArrayList<>();
            for (String root : roots) {
                if (root == null || root.trim().isEmpty() || root.contains("..")) {
                    throw new IllegalArgumentException("invalid root: " + root);
                }
                cleanRoots.add(root.replace('\\', '/').replaceAll("/+$", ""));
            }
            Collections.sort(cleanRoots);
            Set<String> cleanExt = new LinkedHashSet<>();
            for (String ext : extensions) {
                if (ext != null && !ext.trim().isEmpty()) {
                    String normalized = ext.startsWith(".") ? ext : "." + ext;
                    cleanExt.add(normalized.toLowerCase(Locale.ROOT));
                }
            }
            if (cleanExt.isEmpty()) {
                throw new IllegalArgumentException("empty extensions");
            }
            this.roots = Collections.unmodifiableList(cleanRoots);
            this.extensions = Collections.unmodifiableSet(cleanExt);
            this.maxFileBytes = maxFileBytes;
            this.id = AssetHashing.combinedHex("scope-v1", String.join(",", cleanRoots),
                    String.join(",", cleanExt), "max=" + maxFileBytes).substring(0, 24);
        }

        public static Scope defaults() {
            return new Scope(
                    List.of("starsector-core", "mods"),
                    List.of(".jar", ".json", ".fnt", ".properties", ".class", ".csv", ".ini", ".txt", ".ttf", ".otf"),
                    64L * 1024L * 1024L);
        }

        public List<String> roots() { return roots; }
        public Set<String> extensions() { return extensions; }
        public long maxFileBytes() { return maxFileBytes; }
        public String id() { return id; }
    }

    public static final class RefreshStats {
        private final int totalEntries;
        private final int hashedFiles;
        private final int reusedHashes;
        private final int removedFiles;
        private final int skippedFiles;
        private final boolean cacheWritten;

        RefreshStats(int totalEntries, int hashedFiles, int reusedHashes, int removedFiles, int skippedFiles,
                boolean cacheWritten) {
            this.totalEntries = totalEntries;
            this.hashedFiles = hashedFiles;
            this.reusedHashes = reusedHashes;
            this.removedFiles = removedFiles;
            this.skippedFiles = skippedFiles;
            this.cacheWritten = cacheWritten;
        }

        public int totalEntries() { return totalEntries; }
        public int hashedFiles() { return hashedFiles; }
        public int reusedHashes() { return reusedHashes; }
        public int removedFiles() { return removedFiles; }
        public int skippedFiles() { return skippedFiles; }
        public boolean cacheWritten() { return cacheWritten; }
    }

    public static final class RefreshResult {
        private final LaunchIndexData data;
        private final RefreshStats stats;

        RefreshResult(LaunchIndexData data, RefreshStats stats) {
            this.data = data;
            this.stats = stats;
        }

        public LaunchIndexData data() { return data; }
        public RefreshStats stats() { return stats; }
    }

    private final Path gameRoot;
    private final Scope scope;
    private final AssetCacheStore store;
    private final AsyncAssetExecutor executor;
    private volatile LaunchIndexData snapshot;

    public LaunchFileIndex(Path gameRoot, Scope scope, AssetCacheStore store, AsyncAssetExecutor executor) {
        this.gameRoot = gameRoot.toAbsolutePath().normalize();
        this.scope = scope;
        this.store = store;
        this.executor = executor;
    }

    public static LaunchFileIndex forGame(Path gameRoot, AssetCacheStore store) {
        return new LaunchFileIndex(gameRoot, Scope.defaults(), store, null);
    }

    /** Startup-safe read: only reads a verified cache entry; never scans game files and returns null on any miss/corruption. */
    public synchronized LaunchIndexData loadReady() {
        AssetCacheStore.Entry entry = store.readEntry(KIND, KEY, true, requiredAttributes());
        if (entry == null) {
            return null;
        }
        try {
            LaunchIndexData data = LaunchIndexData.parse(entry.data());
            snapshot = data;
            return data;
        } catch (RuntimeException failure) {
            store.remove(KIND, KEY);
            return null;
        }
    }

    /** Non-blocking background warm; returns true when the task was accepted by the executor. */
    public boolean warmAsync() {
        if (executor == null) {
            return false;
        }
        return executor.submit(() -> {
            try {
                refresh(false);
            } catch (RuntimeException ignored) {
                // fail-open: background warm errors never reach the game thread
            }
        });
    }

    /** Explicit install/update/background refresh; hashes changed files and reuses hashes by size+mtime fingerprint. */
    public RefreshResult refresh() {
        return refresh(false);
    }

    public synchronized RefreshResult refresh(boolean forceRehash) {
        LaunchIndexData prior = loadPrior();
        int[] counters = new int[1];
        List<Path> files = collectFiles();
        Collections.sort(files, Comparator.comparing(path -> rel(path)));
        List<LaunchIndexData.Entry> entries = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        int hashed = 0;
        int reused = 0;
        int skipped = counters[0];
        for (Path file : files) {
            String rel = rel(file);
            try {
                long size = Files.size(file);
                long mtime = Files.getLastModifiedTime(file).toMillis();
                LaunchIndexData.Entry old = prior == null ? null : prior.lookup(rel);
                String sha;
                if (!forceRehash && old != null && old.size() == size && old.mtimeMillis() == mtime) {
                    sha = old.sha256();
                    reused++;
                } else {
                    sha = AssetHashing.sha256Hex(file);
                    hashed++;
                }
                entries.add(new LaunchIndexData.Entry(rel, size, mtime, sha));
                seen.add(rel);
            } catch (IOException failure) {
                skipped++;
            }
        }
        int removed = 0;
        if (prior != null) {
            for (LaunchIndexData.Entry old : prior.entries()) {
                if (!seen.contains(old.relPath())) {
                    removed++;
                }
            }
        }
        LaunchIndexData data = new LaunchIndexData(entries);
        boolean written = store.writeEntry(KIND, KEY, data.serialize(), requiredAttributes());
        snapshot = data;
        RefreshStats stats = new RefreshStats(data.size(), hashed, reused, removed, skipped, written);
        return new RefreshResult(data, stats);
    }

    public LaunchIndexData snapshot() {
        return snapshot;
    }

    public LaunchIndexData.Entry lookup(String relPath) {
        LaunchIndexData current = snapshot;
        return current == null ? null : current.lookup(relPath);
    }

    public CacheValidationReport validate() {
        return store.validate(KIND);
    }

    public CacheCleanupReport cleanup() {
        return store.cleanup(KIND);
    }

    /** Restores the previous cache generation; the in-memory snapshot is invalidated so the next loadReady sees it. */
    public synchronized boolean rollback() {
        boolean restored = store.rollback(KIND, KEY);
        snapshot = null;
        return restored;
    }

    public synchronized void clear() {
        store.clear(KIND);
        snapshot = null;
    }

    private LaunchIndexData loadPrior() {
        AssetCacheStore.Entry entry = store.readEntry(KIND, KEY, false, requiredAttributes());
        if (entry == null) {
            return null;
        }
        try {
            return LaunchIndexData.parse(entry.data());
        } catch (RuntimeException failure) {
            return null;
        }
    }

    private Map<String, String> requiredAttributes() {
        return Map.of("schema", SCHEMA, "scopeId", scope.id());
    }

    private List<Path> collectFiles() {
        List<Path> files = new ArrayList<>();
        for (String root : scope.roots()) {
            Path rootPath = gameRoot.resolve(root).normalize();
            if (!rootPath.startsWith(gameRoot) || !Files.isDirectory(rootPath)) {
                continue;
            }
            try (Stream<Path> walk = Files.walk(rootPath)) {
                walk.filter(Files::isRegularFile).forEach(path -> {
                    if (acceptFile(path)) {
                        files.add(path);
                    }
                });
            } catch (IOException ignored) {
                // unreadable roots are skipped; refresh remains fail-open
            }
        }
        return files;
    }

    private boolean acceptFile(Path file) {
        String relative = rel(file);
        if (relative.isEmpty()) {
            return false;
        }
        for (String segment : relative.split("/")) {
            if (segment.startsWith(".") || segment.contains(".bak")) {
                return false;
            }
        }
        int dot = relative.lastIndexOf('.');
        if (dot < 0) {
            return false;
        }
        String ext = relative.substring(dot).toLowerCase(Locale.ROOT);
        if (!scope.extensions().contains(ext)) {
            return false;
        }
        try {
            return Files.size(file) <= scope.maxFileBytes();
        } catch (IOException failure) {
            return false;
        }
    }

    private String rel(Path file) {
        return gameRoot.relativize(file.toAbsolutePath().normalize()).toString().replace('\\', '/');
    }
}
