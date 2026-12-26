package perf.galaxy.assets;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Small verified file store under starcore-data (or a test temp dir).
 * Every entry is data + Properties metadata with SHA-256; writes keep one previous copy for rollback.
 * Corruption is quarantined and reported as a cache miss, never thrown at the caller.
 */
public final class AssetCacheStore {
    public static final int SCHEMA_VERSION = 1;
    private static final Pattern SAFE_NAME = Pattern.compile("[A-Za-z0-9._-]{1,128}");
    private static final String META_SCHEMA = "schema";
    private static final String META_KEY = "key";
    private static final String META_SHA = "sha256";
    private static final String META_BYTES = "bytes";
    private static final String ATTR_PREFIX = "attr.";
    private final Path root;

    public AssetCacheStore(Path root) {
        this.root = root.toAbsolutePath().normalize();
    }

    public Path root() {
        return root;
    }

    public Path kindDir(String kind) {
        return root.resolve(requireSafe(kind, "kind"));
    }

    /** Immutable verified entry returned by {@link #readEntry}. */
    public static final class Entry {
        private final byte[] data;
        private final Map<String, String> attributes;
        private final String sha256;

        Entry(byte[] data, Map<String, String> attributes, String sha256) {
            this.data = data.clone();
            this.attributes = Collections.unmodifiableMap(new LinkedHashMap<>(attributes));
            this.sha256 = sha256;
        }

        public byte[] data() {
            return data.clone();
        }

        public int size() {
            return data.length;
        }

        public String sha256() {
            return sha256;
        }

        public Map<String, String> attributes() {
            return attributes;
        }

        public String attribute(String name) {
            return attributes.get(name);
        }
    }

    public boolean writeEntry(String kind, String key, byte[] data, Map<String, String> attributes) {
        String safeKind = requireSafe(kind, "kind");
        String safeKey = requireSafe(key, "key");
        if (data == null) {
            throw new IllegalArgumentException("data");
        }
        Path dir = root.resolve(safeKind);
        Path tmpData = null;
        Path tmpMeta = null;
        try {
            Files.createDirectories(dir);
            String sha = AssetHashing.sha256Hex(data);
            byte[] metaBytes = encodeMeta(safeKey, sha, data.length, attributes);
            String suffix = ".tmp-" + UUID.randomUUID();
            tmpData = dir.resolve(safeKey + ".bin" + suffix);
            tmpMeta = dir.resolve(safeKey + ".meta" + suffix);
            Files.write(tmpData, data);
            Files.write(tmpMeta, metaBytes);
            backupCurrent(dir, safeKey);
            moveReplace(tmpData, dir.resolve(safeKey + ".bin"));
            moveReplace(tmpMeta, dir.resolve(safeKey + ".meta"));
            return true;
        } catch (IOException failure) {
            deleteQuietly(tmpData);
            deleteQuietly(tmpMeta);
            return false;
        }
    }

    public Entry readEntry(String kind, String key, boolean verifySha) {
        return readEntry(kind, key, verifySha, null);
    }

    public Entry readEntry(String kind, String key, boolean verifySha, Map<String, String> requiredAttributes) {
        String safeKind = requireSafe(kind, "kind");
        String safeKey = requireSafe(key, "key");
        Path dir = root.resolve(safeKind);
        Path bin = dir.resolve(safeKey + ".bin");
        Path meta = dir.resolve(safeKey + ".meta");
        if (!Files.isRegularFile(bin) || !Files.isRegularFile(meta)) {
            return null;
        }
        try {
            Properties props = loadProperties(meta);
            if (!matchesKey(safeKey, props)) {
                quarantine(dir, safeKey);
                return null;
            }
            long expectedBytes = Long.parseLong(props.getProperty(META_BYTES, "-1"));
            long actualBytes = Files.size(bin);
            String expectedSha = props.getProperty(META_SHA, "");
            if (expectedBytes != actualBytes || expectedSha.length() != 64) {
                quarantine(dir, safeKey);
                return null;
            }
            if (requiredAttributes != null && !hasAttributes(props, requiredAttributes)) {
                return null;
            }
            byte[] data = Files.readAllBytes(bin);
            if (data.length != expectedBytes) {
                quarantine(dir, safeKey);
                return null;
            }
            if (verifySha && !expectedSha.equals(AssetHashing.sha256Hex(data))) {
                quarantine(dir, safeKey);
                return null;
            }
            return new Entry(data, attributesOf(props), expectedSha);
        } catch (IOException | IllegalArgumentException failure) {
            quarantine(dir, safeKey);
            return null;
        }
    }

    public boolean rollback(String kind, String key) {
        String safeKind = requireSafe(kind, "kind");
        String safeKey = requireSafe(key, "key");
        Path dir = root.resolve(safeKind);
        Path prevBin = dir.resolve(safeKey + ".bin.prev");
        Path prevMeta = dir.resolve(safeKey + ".meta.prev");
        if (!Files.isRegularFile(prevBin) || !Files.isRegularFile(prevMeta)) {
            return false;
        }
        try {
            Properties props = loadProperties(prevMeta);
            byte[] data = Files.readAllBytes(prevBin);
            if (!matchesKey(safeKey, props) || data.length != Long.parseLong(props.getProperty(META_BYTES, "-1"))
                    || !AssetHashing.sha256Hex(data).equals(props.getProperty(META_SHA, ""))) {
                quarantine(dir, safeKey + ".prev");
                return false;
            }
            Files.deleteIfExists(dir.resolve(safeKey + ".bin"));
            Files.deleteIfExists(dir.resolve(safeKey + ".meta"));
            moveReplace(prevBin, dir.resolve(safeKey + ".bin"));
            moveReplace(prevMeta, dir.resolve(safeKey + ".meta"));
            return true;
        } catch (IOException | IllegalArgumentException failure) {
            return false;
        }
    }

    public boolean remove(String kind, String key) {
        String safeKind = requireSafe(kind, "kind");
        String safeKey = requireSafe(key, "key");
        Path dir = root.resolve(safeKind);
        try {
            Files.deleteIfExists(dir.resolve(safeKey + ".bin"));
            Files.deleteIfExists(dir.resolve(safeKey + ".meta"));
            return true;
        } catch (IOException failure) {
            return false;
        }
    }

    public CacheValidationReport validate(String kind) {
        String safeKind = requireSafe(kind, "kind");
        Path dir = root.resolve(safeKind);
        List<String> valid = new ArrayList<>();
        List<String> invalid = new ArrayList<>();
        List<String> missingMeta = new ArrayList<>();
        List<String> orphanData = new ArrayList<>();
        long bytes = 0;
        int debris = 0;
        if (Files.isDirectory(dir)) {
            List<Path> files = listFiles(dir);
            for (Path file : files) {
                String name = file.getFileName().toString();
                if (isDebris(name)) {
                    debris++;
                } else if (name.endsWith(".bin")) {
                    String key = name.substring(0, name.length() - 4);
                    Path meta = dir.resolve(key + ".meta");
                    if (!Files.isRegularFile(meta)) {
                        orphanData.add(key);
                        continue;
                    }
                    long size = sizeQuietly(file);
                    if (verifyActive(dir, key)) {
                        valid.add(key);
                        bytes += size;
                    } else {
                        invalid.add(key);
                    }
                } else if (name.endsWith(".meta")) {
                    String key = name.substring(0, name.length() - 5);
                    if (!Files.isRegularFile(dir.resolve(key + ".bin"))) {
                        missingMeta.add(key);
                    }
                }
            }
        }
        return new CacheValidationReport(safeKind, valid, invalid, missingMeta, orphanData, debris, bytes);
    }

    public CacheCleanupReport cleanup(String kind) {
        String safeKind = requireSafe(kind, "kind");
        Path dir = root.resolve(safeKind);
        if (!Files.isDirectory(dir)) {
            return new CacheCleanupReport(0, 0, 0, 0);
        }
        List<Path> files = listFiles(dir);
        int corrupt = 0;
        int orphans = 0;
        int temps = 0;
        int previous = 0;
        for (Path file : files) {
            String name = file.getFileName().toString();
            if (name.contains(".corrupt")) {
                corrupt += deleteFile(file);
            } else if (name.contains(".tmp-")) {
                temps += deleteFile(file);
            }
        }
        CacheValidationReport report = validate(safeKind);
        for (String key : report.invalidKeys()) {
            quarantine(dir, key);
            corrupt += deleteFile(dir.resolve(key + ".bin.corrupt"));
            corrupt += deleteFile(dir.resolve(key + ".meta.corrupt"));
        }
        for (String key : report.orphanDataKeys()) {
            corrupt += deleteFile(dir.resolve(key + ".bin"));
        }
        for (String key : report.missingMetaKeys()) {
            corrupt += deleteFile(dir.resolve(key + ".meta"));
        }
        for (Path file : listFiles(dir)) {
            String name = file.getFileName().toString();
            if (name.endsWith(".prev")) {
                previous += deleteFile(file);
            }
        }
        return new CacheCleanupReport(corrupt, report.orphanDataKeys().size(), temps, previous);
    }

    public void clear(String kind) {
        String safeKind = requireSafe(kind, "kind");
        deleteTree(root.resolve(safeKind));
    }

    private static boolean matchesKey(String key, Properties props) {
        return String.valueOf(SCHEMA_VERSION).equals(props.getProperty(META_SCHEMA))
                && key.equals(props.getProperty(META_KEY));
    }

    private static boolean hasAttributes(Properties props, Map<String, String> required) {
        for (Map.Entry<String, String> entry : required.entrySet()) {
            if (entry.getValue() != null && !entry.getValue().equals(props.getProperty(ATTR_PREFIX + entry.getKey()))) {
                return false;
            }
        }
        return true;
    }

    private static Map<String, String> attributesOf(Properties props) {
        Map<String, String> attrs = new LinkedHashMap<>();
        for (String name : props.stringPropertyNames()) {
            if (name.startsWith(ATTR_PREFIX)) {
                attrs.put(name.substring(ATTR_PREFIX.length()), props.getProperty(name));
            }
        }
        return attrs;
    }

    private static byte[] encodeMeta(String key, String sha, int bytes, Map<String, String> attributes) throws IOException {
        Properties props = new Properties();
        props.setProperty(META_SCHEMA, String.valueOf(SCHEMA_VERSION));
        props.setProperty(META_KEY, key);
        props.setProperty(META_SHA, sha);
        props.setProperty(META_BYTES, String.valueOf(bytes));
        if (attributes != null) {
            for (Map.Entry<String, String> entry : attributes.entrySet()) {
                if (entry.getKey() == null || entry.getKey().isEmpty() || entry.getValue() == null) {
                    continue;
                }
                props.setProperty(ATTR_PREFIX + entry.getKey(), entry.getValue());
            }
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        props.store(out, "starcore-asset-cache");
        return out.toByteArray();
    }

    private static Properties loadProperties(Path meta) throws IOException {
        Properties props = new Properties();
        try (ByteArrayInputStream in = new ByteArrayInputStream(Files.readAllBytes(meta))) {
            props.load(in);
        }
        return props;
    }

    private static void backupCurrent(Path dir, String key) throws IOException {
        Path bin = dir.resolve(key + ".bin");
        Path meta = dir.resolve(key + ".meta");
        Path prevBin = dir.resolve(key + ".bin.prev");
        Path prevMeta = dir.resolve(key + ".meta.prev");
        boolean hasActive = Files.isRegularFile(bin) || Files.isRegularFile(meta);
        if (!hasActive) {
            return;
        }
        Files.deleteIfExists(prevBin);
        Files.deleteIfExists(prevMeta);
        if (Files.isRegularFile(bin)) {
            moveReplace(bin, prevBin);
        }
        if (Files.isRegularFile(meta)) {
            moveReplace(meta, prevMeta);
        }
    }

    private static void quarantine(Path dir, String key) {
        Path bin = dir.resolve(key + ".bin");
        Path meta = dir.resolve(key + ".meta");
        try {
            if (Files.isRegularFile(bin)) {
                moveReplace(bin, dir.resolve(key + ".bin.corrupt"));
            }
            if (Files.isRegularFile(meta)) {
                moveReplace(meta, dir.resolve(key + ".meta.corrupt"));
            }
        } catch (IOException ignored) {
            deleteQuietly(bin);
            deleteQuietly(meta);
        }
    }

    private static boolean verifyActive(Path dir, String key) {
        Path bin = dir.resolve(key + ".bin");
        Path meta = dir.resolve(key + ".meta");
        try {
            Properties props = loadProperties(meta);
            if (!matchesKey(key, props)) {
                return false;
            }
            byte[] data = Files.readAllBytes(bin);
            return data.length == Long.parseLong(props.getProperty(META_BYTES, "-1"))
                    && AssetHashing.sha256Hex(data).equals(props.getProperty(META_SHA, ""));
        } catch (IOException | IllegalArgumentException failure) {
            return false;
        }
    }

    private static List<Path> listFiles(Path dir) {
        List<Path> files = new ArrayList<>();
        try (Stream<Path> stream = Files.list(dir)) {
            stream.filter(Files::isRegularFile).forEach(files::add);
        } catch (IOException ignored) {
            return files;
        }
        Collections.sort(files);
        return files;
    }

    private static boolean isDebris(String name) {
        return name.contains(".tmp-") || name.contains(".corrupt") || name.endsWith(".prev");
    }

    private static String requireSafe(String value, String label) {
        if (value == null || !SAFE_NAME.matcher(value).matches()) {
            throw new IllegalArgumentException("unsafe cache " + label + ": " + value);
        }
        return value;
    }

    private static void moveReplace(Path source, Path target) throws IOException {
        try {
            Files.move(source, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } catch (AtomicMoveNotSupportedException failure) {
            Files.move(source, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static int deleteFile(Path file) {
        try {
            return Files.deleteIfExists(file) ? 1 : 0;
        } catch (IOException failure) {
            return 0;
        }
    }

    private static long sizeQuietly(Path file) {
        try {
            return Files.size(file);
        } catch (IOException failure) {
            return 0L;
        }
    }

    private static void deleteQuietly(Path file) {
        if (file != null) {
            try {
                Files.deleteIfExists(file);
            } catch (IOException ignored) {
            }
        }
    }

    private static void deleteTree(Path dir) {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            walk.sorted(Collections.reverseOrder()).forEach(FilesQuiet::delete);
        } catch (IOException ignored) {
        }
    }

    private static final class FilesQuiet {
        private FilesQuiet() {
        }

        static void delete(Path path) {
            try {
                Files.deleteIfExists(path);
            } catch (IOException ignored) {
            }
        }
    }
}
