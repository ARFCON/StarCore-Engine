package perf.galaxy.assets;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * Content-addressed Janino/script class cache keyed by source hash + classpath fingerprint + compiler version.
 * Cache hits return exact class bytes; any miss/corruption falls back to the supplied compiler and never throws from cache I/O.
 */
public final class JaninoScriptCache {
    public static final String KIND = "janino";
    public static final String SCHEMA = "1";
    private static final int HEADER = 0x4A433031;
    private static final int MAX_CLASSES = 64;
    private static final int MAX_TOTAL_BYTES = 16 * 1024 * 1024;
    private final AssetCacheStore store;
    private final String compilerVersion;

    public static final class LoadResult {
        private final CompiledScript script;
        private final boolean fromCache;

        LoadResult(CompiledScript script, boolean fromCache) {
            this.script = script;
            this.fromCache = fromCache;
        }

        public CompiledScript script() { return script; }
        public boolean fromCache() { return fromCache; }
    }

    public JaninoScriptCache(AssetCacheStore store, String compilerVersion) {
        this.store = Objects.requireNonNull(store, "store");
        if (compilerVersion == null || compilerVersion.trim().isEmpty()) {
            throw new IllegalArgumentException("compilerVersion");
        }
        this.compilerVersion = compilerVersion;
    }

    /** Cache key for one (scriptName, source, classpath, compiler) tuple. */
    public String cacheKey(String scriptName, String source, String classpathFingerprint) {
        return AssetHashing.combinedHex("janino-v1", compilerVersion, safe(scriptName), safe(source), safe(classpathFingerprint));
    }

    /** Cache-only lookup; never invokes a compiler or blocks on one. */
    public CompiledScript peek(String scriptName, String source, String classpathFingerprint) {
        String key = cacheKey(scriptName, source, classpathFingerprint);
        AssetCacheStore.Entry entry = store.readEntry(KIND, key, true, attributes(scriptName, source, classpathFingerprint));
        if (entry == null) {
            return null;
        }
        try {
            return decode(entry.data());
        } catch (IOException | RuntimeException failure) {
            store.remove(KIND, key);
            return null;
        }
    }

    /** Cache hit or compile fallback; cache write failures are ignored so runtime still receives compiled classes. */
    public LoadResult getOrCompile(String scriptName, String source, String classpathFingerprint, ScriptCompiler compiler)
            throws Exception {
        return resolve(scriptName, source, classpathFingerprint, compiler, false);
    }

    /** Explicit offline/install/background refresh that recompiles and keeps the previous entry for rollback. */
    public LoadResult recompile(String scriptName, String source, String classpathFingerprint, ScriptCompiler compiler)
            throws Exception {
        return resolve(scriptName, source, classpathFingerprint, compiler, true);
    }

    private LoadResult resolve(String scriptName, String source, String classpathFingerprint, ScriptCompiler compiler,
            boolean forceCompile) throws Exception {
        Objects.requireNonNull(compiler, "compiler");
        if (!forceCompile) {
            CompiledScript cached = peek(scriptName, source, classpathFingerprint);
            if (cached != null) {
                return new LoadResult(cached, true);
            }
        }
        CompiledScript compiled = compiler.compile(scriptName, source, classpathFingerprint);
        if (compiled == null) {
            throw new IllegalStateException("compiler returned null");
        }
        byte[] data = encode(compiled);
        String key = cacheKey(scriptName, source, classpathFingerprint);
        store.writeEntry(KIND, key, data, attributes(scriptName, source, classpathFingerprint));
        return new LoadResult(compiled, false);
    }

    public CacheValidationReport validate() {
        return store.validate(KIND);
    }

    public CacheCleanupReport cleanup() {
        return store.cleanup(KIND);
    }

    public boolean rollback(String scriptName, String source, String classpathFingerprint) {
        return store.rollback(KIND, cacheKey(scriptName, source, classpathFingerprint));
    }

    public void clear() {
        store.clear(KIND);
    }

    private Map<String, String> attributes(String scriptName, String source, String classpathFingerprint) {
        return Map.of("schema", SCHEMA, "sourceHash", AssetHashing.sha256Hex(safe(source)),
                "classpathHash", AssetHashing.sha256Hex(safe(classpathFingerprint)),
                "compilerVersion", compilerVersion, "scriptName", safe(scriptName));
    }

    private static String safe(String value) {
        return value == null ? "" : value;
    }

    private static byte[] encode(CompiledScript script) {
        try {
            ByteArrayOutputStream buffer = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(buffer)) {
                out.writeInt(HEADER);
                out.writeInt(script.classes().size());
                int total = 0;
                for (CompiledScript.ClassFile file : script.classes()) {
                    total += file.size();
                    if (total > MAX_TOTAL_BYTES) {
                        throw new IllegalArgumentException("compiled script too large");
                    }
                    out.writeUTF(file.name());
                    byte[] bytes = file.bytes();
                    out.writeInt(bytes.length);
                    out.write(bytes);
                }
            }
            return buffer.toByteArray();
        } catch (IOException failure) {
            throw new IllegalStateException("encode failed", failure);
        }
    }

    private static CompiledScript decode(byte[] data) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(data))) {
            if (in.readInt() != HEADER) {
                throw new IOException("bad header");
            }
            int count = in.readInt();
            if (count <= 0 || count > MAX_CLASSES) {
                throw new IOException("bad class count");
            }
            List<CompiledScript.ClassFile> files = new ArrayList<>();
            int total = 0;
            for (int index = 0; index < count; index++) {
                String name = in.readUTF();
                int length = in.readInt();
                if (length < 0 || length > MAX_TOTAL_BYTES || total + length > MAX_TOTAL_BYTES) {
                    throw new IOException("bad class size");
                }
                byte[] bytes = new byte[length];
                in.readFully(bytes);
                files.add(new CompiledScript.ClassFile(name, bytes));
                total += length;
            }
            if (in.read() != -1) {
                throw new IOException("trailing bytes");
            }
            return new CompiledScript(files);
        }
    }
}
