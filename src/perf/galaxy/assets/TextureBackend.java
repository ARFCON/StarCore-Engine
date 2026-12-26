package perf.galaxy.assets;

import java.util.Objects;

/** Pluggable texture load/release hooks; production wraps the game's original decode/upload path. */
public interface TextureBackend {
    Loaded load(TextureDescriptor descriptor) throws Exception;

    void release(Loaded loaded) throws Exception;

    /** Loaded original-format texture; payload bytes must be the untouched original pixels. */
    final class Loaded {
        private final String format;
        private final long vramBytes;
        private final byte[] payload;

        public Loaded(String format, long vramBytes, byte[] payload) {
            if (format == null || format.trim().isEmpty()) {
                throw new IllegalArgumentException("format");
            }
            if (vramBytes < 0) {
                throw new IllegalArgumentException("vramBytes");
            }
            this.format = format;
            this.vramBytes = vramBytes;
            this.payload = Objects.requireNonNull(payload, "payload").clone();
        }

        public String format() { return format; }
        public long vramBytes() { return vramBytes; }
        public byte[] payload() { return payload.clone(); }
        public int payloadSize() { return payload.length; }
    }
}
