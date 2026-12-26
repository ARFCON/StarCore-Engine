package perf.galaxy.assets;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Immutable content-hash launch file index snapshot with deterministic text serialization. */
public final class LaunchIndexData {
    public static final String MAGIC = "STARCORE_LAUNCH_INDEX_V1";
    private static final int MAX_ENTRIES = 2_000_000;
    private final List<Entry> entries;
    private final Map<String, Entry> byPath;

    public static final class Entry {
        private final String relPath;
        private final long size;
        private final long mtimeMillis;
        private final String sha256;

        public Entry(String relPath, long size, long mtimeMillis, String sha256) {
            if (relPath == null || relPath.isEmpty() || relPath.indexOf('\t') >= 0 || relPath.indexOf('\n') >= 0) {
                throw new IllegalArgumentException("invalid index path");
            }
            if (size < 0 || mtimeMillis < 0 || sha256 == null || sha256.length() != 64) {
                throw new IllegalArgumentException("invalid index entry");
            }
            this.relPath = relPath;
            this.size = size;
            this.mtimeMillis = mtimeMillis;
            this.sha256 = sha256;
        }

        public String relPath() { return relPath; }
        public long size() { return size; }
        public long mtimeMillis() { return mtimeMillis; }
        public String sha256() { return sha256; }
    }

    public LaunchIndexData(List<Entry> entries) {
        List<Entry> sorted = new ArrayList<>(entries == null ? Collections.emptyList() : entries);
        Collections.sort(sorted, (left, right) -> left.relPath.compareTo(right.relPath));
        Map<String, Entry> map = new HashMap<>();
        for (Entry entry : sorted) {
            map.put(entry.relPath, entry);
        }
        this.entries = Collections.unmodifiableList(sorted);
        this.byPath = Collections.unmodifiableMap(map);
    }

    public List<Entry> entries() { return entries; }
    public int size() { return entries.size(); }
    public Entry lookup(String relPath) { return byPath.get(relPath); }

    public byte[] serialize() {
        StringBuilder out = new StringBuilder(MAGIC).append('\n');
        for (Entry entry : entries) {
            out.append(escape(entry.relPath)).append('\t').append(entry.size).append('\t')
                    .append(entry.mtimeMillis).append('\t').append(entry.sha256).append('\n');
        }
        return out.toString().getBytes(StandardCharsets.UTF_8);
    }

    public static LaunchIndexData parse(byte[] bytes) {
        if (bytes == null) {
            throw new IllegalArgumentException("empty index");
        }
        String text = new String(bytes, StandardCharsets.UTF_8);
        String[] lines = text.split("\n", -1);
        if (lines.length == 0 || !MAGIC.equals(lines[0])) {
            throw new IllegalArgumentException("index magic mismatch");
        }
        List<Entry> list = new ArrayList<>();
        for (int index = 1; index < lines.length; index++) {
            String line = lines[index];
            if (line.isEmpty()) {
                continue;
            }
            if (list.size() >= MAX_ENTRIES) {
                throw new IllegalArgumentException("index too large");
            }
            String[] parts = line.split("\t", -1);
            if (parts.length != 4) {
                throw new IllegalArgumentException("bad index line " + index);
            }
            list.add(new Entry(unescape(parts[0]), Long.parseLong(parts[1]), Long.parseLong(parts[2]), parts[3]));
        }
        return new LaunchIndexData(list);
    }

    static String escape(String value) {
        return value.replace("%", "%25").replace("\t", "%09").replace("\n", "%0A").replace("\r", "%0D");
    }

    static String unescape(String value) {
        StringBuilder out = new StringBuilder(value.length());
        for (int index = 0; index < value.length(); index++) {
            char current = value.charAt(index);
            if (current == '%' && index + 2 < value.length()) {
                String code = value.substring(index + 1, index + 3);
                if ("25".equals(code)) { out.append('%'); index += 2; continue; }
                if ("09".equals(code)) { out.append('\t'); index += 2; continue; }
                if ("0A".equals(code)) { out.append('\n'); index += 2; continue; }
                if ("0D".equals(code)) { out.append('\r'); index += 2; continue; }
            }
            out.append(current);
        }
        return out.toString();
    }
}
