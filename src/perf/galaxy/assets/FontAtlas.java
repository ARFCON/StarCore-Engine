package perf.galaxy.assets;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Immutable HD font artifact bundle (for example .fnt + _0.png) stored verbatim in cache. */
public final class FontAtlas {
    private final Map<String, byte[]> artifacts;
    private final long totalBytes;

    public FontAtlas(Map<String, byte[]> artifacts) {
        if (artifacts == null || artifacts.isEmpty()) {
            throw new IllegalArgumentException("empty font atlas");
        }
        TreeMap<String, byte[]> sorted = new TreeMap<>();
        long total = 0L;
        for (Map.Entry<String, byte[]> entry : artifacts.entrySet()) {
            String name = entry.getKey();
            if (name == null || name.trim().isEmpty() || name.contains("/") || name.contains("\\")
                    || name.contains("..") || entry.getValue() == null) {
                throw new IllegalArgumentException("invalid font artifact: " + name);
            }
            byte[] copy = entry.getValue().clone();
            sorted.put(name, copy);
            total += copy.length;
        }
        this.artifacts = Collections.unmodifiableMap(new LinkedHashMap<>(sorted));
        this.totalBytes = total;
    }

    public Map<String, byte[]> artifacts() {
        return artifacts;
    }

    public byte[] artifact(String name) {
        byte[] bytes = artifacts.get(name);
        return bytes == null ? null : bytes.clone();
    }

    public long totalBytes() {
        return totalBytes;
    }

    public int artifactCount() {
        return artifacts.size();
    }
}
