package perf.galaxy.assets;

import static perf.galaxy.assets.AssetTestSupport.bytes;
import static perf.galaxy.assets.AssetTestSupport.check;
import static perf.galaxy.assets.AssetTestSupport.checkEq;
import static perf.galaxy.assets.AssetTestSupport.inTemp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.test.TestRunner;

final class FontBridgeTest {
    private FontBridgeTest() {
    }

    static void register(final TestRunner runner) {
        runner.run("font bridge: resolve before prewarm falls back without rasterizer", FontBridgeTest::fallbackAndPrewarm);
        runner.run("font bridge: fingerprint version mismatch corrupt repair and rollback", FontBridgeTest::mismatchCorruptRollback);
        runner.run("font bridge: prewarmAsync non-blocking and clear", FontBridgeTest::asyncAndClear);
    }

    static final class Rasterizer implements CachedFontBridge.Rasterizer {
        final AtomicInteger calls = new AtomicInteger();

        @Override
        public FontAtlas generate(FontRequest request, byte[] descriptorBytes, byte[] ttfBytes) {
            int call = calls.incrementAndGet();
            Map<String, byte[]> artifacts = new LinkedHashMap<>();
            artifacts.put("f.fnt", bytes(90 + call));
            artifacts.put("f_0.png", bytes(80 + call, 1));
            return new FontAtlas(artifacts);
        }
    }

    static final class Fixture {
        String fingerprint(byte[] desc, byte[] ttf) {
            return FontRequest.fingerprint(desc, ttf);
        }
    }

    private static boolean fallbackTo(CachedFontBridge.Resolution resolution, Path descriptorPath) {
        return !resolution.highDefinition() && resolution.atlas() == null
                && descriptorPath.toString().equals(resolution.fallbackDescriptorPath());
    }

    private static void fallbackAndPrewarm() {
        inTemp(dir -> {
            Path descFile = dir.resolve("f.fnt");
            Path ttfFile = dir.resolve("f.ttf");
            byte[] desc = bytes(1, 2, 3);
            byte[] ttf = bytes(4, 5, 6);
            Files.write(descFile, desc);
            Files.write(ttfFile, ttf);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            Rasterizer rasterizer = new Rasterizer();
            CachedFontBridge bridge = new CachedFontBridge(store, rasterizer, "gen-1");
            FontRequest request = new FontRequest("small_fonts8", descFile.toString(), ttfFile.toString(), 2, "");
            CachedFontBridge.Resolution miss = bridge.resolve(request);
            check(fallbackTo(miss, descFile), "not prewarmed resolve returns original descriptor");
            checkEq(0, rasterizer.calls.get(), "resolve never invokes rasterizer");
            String fingerprint = FontRequest.fingerprint(desc, ttf);
            FontRequest stamped = request.withSourceFingerprint(fingerprint);
            CachedFontBridge.Resolution prewarmed = bridge.prewarm(stamped, desc, ttf);
            check(prewarmed.highDefinition() && rasterizer.calls.get() == 1, "prewarm rasterizes once");
            CachedFontBridge.Resolution hit = bridge.resolve(stamped);
            check(hit.highDefinition() && hit.atlas() != null, "resolve reads HD cache");
            check(Arrays.equals(bytes(81, 1), hit.atlas().artifact("f_0.png")), "cached artifact bytes preserved");
            check(Arrays.equals(bytes(91), hit.atlas().artifact("f.fnt")), "cached descriptor bytes preserved");
            checkEq(1, rasterizer.calls.get(), "cache hit does not rasterize");
            check(bridge.resolve(request).highDefinition(), "empty request fingerprint accepts ready cache");
            checkEq(fingerprint, FontRequest.fingerprint(desc.clone(), ttf.clone()), "fingerprint deterministic");
            checkEq(AssetHashing.sha256Hex(descFile), AssetHashing.sha256Hex(desc), "source descriptor untouched");
            checkEq(AssetHashing.sha256Hex(ttfFile), AssetHashing.sha256Hex(ttf), "source ttf untouched");
        });
    }

    private static void mismatchCorruptRollback() {
        inTemp(dir -> {
            Path descFile = dir.resolve("f.fnt");
            Path ttfFile = dir.resolve("f.ttf");
            byte[] desc = bytes(1, 2, 3);
            byte[] ttf = bytes(4, 5, 6);
            Files.write(descFile, desc);
            Files.write(ttfFile, ttf);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            Rasterizer rasterizer = new Rasterizer();
            CachedFontBridge bridge = new CachedFontBridge(store, rasterizer, "gen-1");
            FontRequest request = new FontRequest("small_fonts8", descFile.toString(), ttfFile.toString(), 2, "");
            String fingerprint = FontRequest.fingerprint(desc, ttf);
            FontRequest stamped = request.withSourceFingerprint(fingerprint);
            bridge.prewarm(stamped, desc, ttf);
            check(fallbackTo(bridge.resolve(request.withSourceFingerprint("wrong-fp")), descFile),
                    "fingerprint mismatch returns fallback");
            checkEq(1, rasterizer.calls.get(), "fingerprint mismatch does not rasterize");
            Files.write(store.kindDir(CachedFontBridge.KIND).resolve(bridge.cacheKey(request) + ".bin"), bytes(1, 2));
            check(fallbackTo(bridge.resolve(stamped), descFile), "corrupt cache returns fallback");
            checkEq(1, rasterizer.calls.get(), "corrupt resolve does not rasterize");
            bridge.prewarm(stamped, desc, ttf);
            checkEq(2, rasterizer.calls.get(), "prewarm repairs corrupt cache");
            check(bridge.resolve(stamped).highDefinition(), "repaired cache resolves HD");
            CachedFontBridge bridge2 = new CachedFontBridge(store, rasterizer, "gen-2");
            check(fallbackTo(bridge2.resolve(stamped), descFile), "generator version mismatch falls back");
            bridge2.prewarm(stamped, desc, ttf);
            checkEq(3, rasterizer.calls.get(), "gen-2 prewarm generates");
            check(bridge2.resolve(stamped).highDefinition(), "gen-2 cache resolves");
            check(bridge.rollback(request), "rollback succeeds");
            CachedFontBridge.Resolution restored = bridge.resolve(stamped);
            check(restored.highDefinition() && Arrays.equals(bytes(82, 1), restored.atlas().artifact("f_0.png")),
                    "rollback restored gen-1 atlas");
            boolean mismatch = false;
            try {
                bridge.prewarm(request.withSourceFingerprint("bad"), desc, ttf);
            } catch (IllegalArgumentException expected) {
                mismatch = true;
            }
            check(mismatch, "prewarm rejects conflicting request fingerprint");
            checkEq(3, rasterizer.calls.get(), "rejected prewarm does not rasterize");
        });
    }

    private static void asyncAndClear() {
        inTemp(dir -> {
            Path descFile = dir.resolve("f.fnt");
            Path ttfFile = dir.resolve("f.ttf");
            byte[] desc = bytes(1, 2, 3);
            byte[] ttf = bytes(4, 5, 6);
            Files.write(descFile, desc);
            Files.write(ttfFile, ttf);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            Rasterizer rasterizer = new Rasterizer();
            CachedFontBridge bridge = new CachedFontBridge(store, rasterizer, "gen-1");
            AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
            FontRequest asyncRequest = new FontRequest("big_fonts", descFile.toString(), ttfFile.toString(), 3, "");
            check(fallbackTo(bridge.resolve(asyncRequest), descFile), "async font not ready returns fallback");
            check(bridge.prewarmAsync(executor, asyncRequest, desc, ttf), "prewarmAsync accepted");
            checkEq(0, rasterizer.calls.get(), "async prewarm not run inline");
            check(fallbackTo(bridge.resolve(asyncRequest), descFile), "still fallback before worker runs");
            executor.runAll();
            checkEq(1, rasterizer.calls.get(), "background prewarm rasterized");
            check(bridge.resolve(asyncRequest).highDefinition(), "background prewarm resolves HD");
            bridge.cleanup();
            bridge.clear();
            check(fallbackTo(bridge.resolve(asyncRequest), descFile), "clear removes HD cache");
            checkEq(0, bridge.validate().validCount(), "font cache empty after clear");
        });
    }
}
