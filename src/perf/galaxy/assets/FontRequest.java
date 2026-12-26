package perf.galaxy.assets;

import java.util.Objects;
import java.util.regex.Pattern;

/** Immutable HD font request; cache identity is fontId@scale, source fingerprint records the exact input generation. */
public final class FontRequest {
    private static final Pattern SAFE_ID = Pattern.compile("[A-Za-z0-9._-]{1,64}");
    private final String fontId;
    private final String descriptorPath;
    private final String ttfPath;
    private final int scale;
    private final String sourceFingerprint;

    public FontRequest(String fontId, String descriptorPath, String ttfPath, int scale, String sourceFingerprint) {
        if (fontId == null || !SAFE_ID.matcher(fontId).matches()) {
            throw new IllegalArgumentException("unsafe fontId: " + fontId);
        }
        if (descriptorPath == null || descriptorPath.trim().isEmpty()) {
            throw new IllegalArgumentException("descriptorPath");
        }
        if (scale < 2 || scale > 8) {
            throw new IllegalArgumentException("scale must be 2..8");
        }
        this.fontId = fontId;
        this.descriptorPath = descriptorPath;
        this.ttfPath = ttfPath == null ? "" : ttfPath;
        this.scale = scale;
        this.sourceFingerprint = sourceFingerprint == null ? "" : sourceFingerprint;
    }

    public static String fingerprint(byte[] descriptorBytes, byte[] ttfBytes) {
        Objects.requireNonNull(descriptorBytes, "descriptorBytes");
        byte[] ttf = ttfBytes == null ? new byte[0] : ttfBytes;
        return AssetHashing.combinedHex("font-src-v1", AssetHashing.sha256Hex(descriptorBytes),
                AssetHashing.sha256Hex(ttf));
    }

    public FontRequest withSourceFingerprint(String fingerprint) {
        return new FontRequest(fontId, descriptorPath, ttfPath, scale, fingerprint);
    }

    public String fontId() { return fontId; }
    public String descriptorPath() { return descriptorPath; }
    public String ttfPath() { return ttfPath; }
    public int scale() { return scale; }
    public String sourceFingerprint() { return sourceFingerprint; }
}
