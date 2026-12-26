package perf.galaxy.assets;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;

/**
 * Metadata-only texture descriptor. Pixels stay in their original format; this class never encodes or downsamples.
 * vramBytes is the original-format GPU residency estimate supplied by the caller/estimator.
 */
public final class TextureDescriptor {
    private final String key;
    private final String sourcePath;
    private final int width;
    private final int height;
    private final String format;
    private final String contentHash;
    private final long vramBytes;
    private final Set<String> sceneTags;

    public TextureDescriptor(String key, String sourcePath, int width, int height, String format,
            String contentHash, long vramBytes, Set<String> sceneTags) {
        this.key = requireText(key, "key");
        this.sourcePath = sourcePath == null ? "" : sourcePath;
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("texture dimensions must be positive");
        }
        this.width = width;
        this.height = height;
        this.format = requireText(format, "format");
        this.contentHash = requireText(contentHash, "contentHash");
        if (vramBytes < 0) {
            throw new IllegalArgumentException("vramBytes must be >= 0");
        }
        this.vramBytes = vramBytes;
        LinkedHashSet<String> tags = new LinkedHashSet<>();
        if (sceneTags != null) {
            for (String tag : sceneTags) {
                if (tag != null && !tag.isEmpty()) {
                    tags.add(tag);
                }
            }
        }
        this.sceneTags = Collections.unmodifiableSet(tags);
    }

    /** Uncompressed RGBA8 estimate only (4 bytes/pixel, no mipmaps); never triggers a transcode. */
    public static long estimateRgba8Bytes(int width, int height) {
        if (width <= 0 || height <= 0) {
            throw new IllegalArgumentException("texture dimensions must be positive");
        }
        return (long) width * (long) height * 4L;
    }

    public String key() { return key; }
    public String sourcePath() { return sourcePath; }
    public int width() { return width; }
    public int height() { return height; }
    public String format() { return format; }
    public String contentHash() { return contentHash; }
    public long vramBytes() { return vramBytes; }
    public Set<String> sceneTags() { return sceneTags; }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof TextureDescriptor)) {
            return false;
        }
        TextureDescriptor that = (TextureDescriptor) other;
        return key.equals(that.key) && format.equals(that.format) && contentHash.equals(that.contentHash);
    }

    @Override
    public int hashCode() {
        return Objects.hash(key, format, contentHash);
    }

    private static String requireText(String value, String label) {
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException(label + " must not be blank");
        }
        return value;
    }
}
