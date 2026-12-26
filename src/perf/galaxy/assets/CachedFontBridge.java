package perf.galaxy.assets;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/**
 * HD font bridge: startup resolve() only reads a ready verified cache entry (never rasterizes),
 * while prewarm()/prewarmAsync() generate at install/update/background time. Missing/corrupt entries fall back to the original descriptor.
 */
public final class CachedFontBridge {
    public static final String KIND = "font";
    public static final String SCHEMA = "1";
    private static final int HEADER = 0x464F4E54;
    private static final int MAX_ARTIFACTS = 16;
    private static final int MAX_TOTAL_BYTES = 64 * 1024 * 1024;
    private final AssetCacheStore store;
    private final Rasterizer rasterizer;
    private final String generatorVersion;

    /** Production adapter wraps the game's HD font generator (for example offline pre-render); tests use a stub. */
    public interface Rasterizer {
        FontAtlas generate(FontRequest request, byte[] descriptorBytes, byte[] ttfBytes) throws Exception;
    }

    /** Either an HD atlas or an immediate fallback to the original bitmap font descriptor. */
    public static final class Resolution {
        private final boolean highDefinition;
        private final FontAtlas atlas;
        private final String fallbackDescriptorPath;
        private final String fontId;
        private final int scale;

        private Resolution(boolean highDefinition, FontAtlas atlas, String fallbackDescriptorPath, FontRequest request) {
            this.highDefinition = highDefinition;
            this.atlas = atlas;
            this.fallbackDescriptorPath = fallbackDescriptorPath;
            this.fontId = request.fontId();
            this.scale = request.scale();
        }

        static Resolution fallback(FontRequest request) {
            return new Resolution(false, null, request.descriptorPath(), request);
        }

        static Resolution highDefinition(FontRequest request, FontAtlas atlas) {
            return new Resolution(true, atlas, request.descriptorPath(), request);
        }

        public boolean highDefinition() { return highDefinition; }
        public FontAtlas atlas() { return atlas; }
        public String fallbackDescriptorPath() { return fallbackDescriptorPath; }
        public String fontId() { return fontId; }
        public int scale() { return scale; }
    }

    public CachedFontBridge(AssetCacheStore store, Rasterizer rasterizer, String generatorVersion) {
        this.store = Objects.requireNonNull(store, "store");
        this.rasterizer = Objects.requireNonNull(rasterizer, "rasterizer");
        if (generatorVersion == null || generatorVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("generatorVersion");
        }
        this.generatorVersion = generatorVersion;
    }

    public String cacheKey(FontRequest request) {
        return AssetHashing.combinedHex("font-v1", request.fontId(), Integer.toString(request.scale()));
    }

    /** Zero-generation startup path: verified cache read only, fallback on any miss/mismatch/corruption. */
    public Resolution resolve(FontRequest request) {
        try {
            String key = cacheKey(request);
            AssetCacheStore.Entry entry = store.readEntry(KIND, key, true, requiredAttributes(request, true));
            if (entry == null) {
                return Resolution.fallback(request);
            }
            FontAtlas atlas = decode(entry.data());
            return Resolution.highDefinition(request, atlas);
        } catch (IOException | RuntimeException failure) {
            return Resolution.fallback(request);
        }
    }

    /** Offline/install/background generation; writes one cache entry (previous generation kept for rollback). */
    public Resolution prewarm(FontRequest request, byte[] descriptorBytes, byte[] ttfBytes) throws Exception {
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(descriptorBytes, "descriptorBytes");
        byte[] desc = descriptorBytes.clone();
        byte[] ttf = ttfBytes == null ? new byte[0] : ttfBytes.clone();
        String actualFingerprint = FontRequest.fingerprint(desc, ttf);
        if (!request.sourceFingerprint().isEmpty() && !request.sourceFingerprint().equals(actualFingerprint)) {
            throw new IllegalArgumentException("font source fingerprint mismatch");
        }
        FontAtlas atlas = rasterizer.generate(request, desc.clone(), ttf.clone());
        if (atlas == null) {
            throw new IllegalStateException("font rasterizer returned null");
        }
        byte[] data = encode(atlas);
        Map<String, String> attrs = requiredAttributes(request, false);
        attrs.put("sourceFingerprint", actualFingerprint);
        attrs.put("descriptorHash", AssetHashing.sha256Hex(desc));
        attrs.put("ttfHash", AssetHashing.sha256Hex(ttf));
        store.writeEntry(KIND, cacheKey(request), data, attrs);
        return Resolution.highDefinition(request, atlas);
    }

    /** Background warm hook; startup resolve stays fallback until the queued task finishes. */
    public boolean prewarmAsync(AsyncAssetExecutor executor, FontRequest request, byte[] descriptorBytes, byte[] ttfBytes) {
        if (executor == null || request == null || descriptorBytes == null) {
            return false;
        }
        byte[] desc = descriptorBytes.clone();
        byte[] ttf = ttfBytes == null ? new byte[0] : ttfBytes.clone();
        return executor.submit(() -> {
            try {
                prewarm(request, desc, ttf);
            } catch (Throwable ignored) {
                // fail-open: background warming never affects the game thread
            }
        });
    }

    public CacheValidationReport validate() {
        return store.validate(KIND);
    }

    public CacheCleanupReport cleanup() {
        return store.cleanup(KIND);
    }

    public boolean rollback(FontRequest request) {
        return store.rollback(KIND, cacheKey(request));
    }

    public void clear() {
        store.clear(KIND);
    }

    private Map<String, String> requiredAttributes(FontRequest request, boolean strictFingerprint) {
        Map<String, String> attrs = new HashMap<>();
        attrs.put("schema", SCHEMA);
        attrs.put("generatorVersion", generatorVersion);
        attrs.put("fontId", request.fontId());
        attrs.put("scale", Integer.toString(request.scale()));
        if (strictFingerprint && !request.sourceFingerprint().isEmpty()) {
            attrs.put("sourceFingerprint", request.sourceFingerprint());
        }
        return attrs;
    }

    private static byte[] encode(FontAtlas atlas) {
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(buffer)) {
                out.writeInt(HEADER);
                Map<String, byte[]> artifacts = atlas.artifacts();
                out.writeInt(artifacts.size());
                int total = 0;
                for (Map.Entry<String, byte[]> entry : artifacts.entrySet()) {
                    byte[] bytes = entry.getValue();
                    total += bytes.length;
                    if (total > MAX_TOTAL_BYTES) {
                        throw new IllegalArgumentException("font atlas too large");
                    }
                    out.writeUTF(entry.getKey());
                    out.writeInt(bytes.length);
                    out.write(bytes);
                }
            }
            return buffer.toByteArray();
        } catch (IOException failure) {
            throw new IllegalStateException("encode failed", failure);
        }
    }

    private static FontAtlas decode(byte[] data) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            if (in.readInt() != HEADER) {
                throw new IOException("bad font cache header");
            }
            int count = in.readInt();
            if (count <= 0 || count > MAX_ARTIFACTS) {
                throw new IOException("bad artifact count");
            }
            Map<String, byte[]> artifacts = new LinkedHashMap<>();
            int total = 0;
            for (int index = 0; index < count; index++) {
                String name = in.readUTF();
                int length = in.readInt();
                if (length < 0 || length > MAX_TOTAL_BYTES || total + length > MAX_TOTAL_BYTES) {
                    throw new IOException("bad artifact size");
                }
                byte[] bytes = new byte[length];
                in.readFully(bytes);
                artifacts.put(name, bytes);
                total += length;
            }
            if (in.read() != -1) {
                throw new IOException("trailing bytes");
            }
            return new FontAtlas(artifacts);
        }
    }
}
