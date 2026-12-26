package perf.galaxy.assets;

import static perf.galaxy.assets.AssetTestSupport.bytes;
import static perf.galaxy.assets.AssetTestSupport.check;
import static perf.galaxy.assets.AssetTestSupport.checkEq;
import static perf.galaxy.assets.AssetTestSupport.inTemp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.test.TestRunner;

final class NormalMapCacheTest {
    private NormalMapCacheTest() {
    }

    static void register(final TestRunner runner) {
        runner.run("normal cache: generate cache share by source hash and options mismatch", NormalMapCacheTest::generateShareOptions);
        runner.run("normal cache: corrupt regenerates and generator failure leaves source untouched", NormalMapCacheTest::corruptAndFailure);
        runner.run("normal cache: rollback source file unchanged and clear", NormalMapCacheTest::rollbackSourceFileAndClear);
    }

    private static void generateShareOptions() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            NormalMapCache cache = new NormalMapCache(store);
            NormalMapCache.Options options = NormalMapCache.Options.defaults();
            byte[] source = bytes(10, 20, 30, 40);
            AtomicInteger calls = new AtomicInteger();
            NormalMapCache.Generator generator = (src, opts) -> {
                calls.incrementAndGet();
                byte[] out = new byte[src.length];
                for (int index = 0; index < src.length; index++) {
                    out[index] = (byte) (src[index] ^ 0x55);
                }
                return out;
            };
            NormalMapCache.Result first = cache.getOrGenerate(source, options, generator);
            check(!first.fromCache() && calls.get() == 1, "first call generates");
            check(Arrays.equals(bytes(10, 20, 30, 40), source), "source array not mutated");
            NormalMapCache.Result second = cache.getOrGenerate(source.clone(), options, generator);
            check(second.fromCache() && calls.get() == 1, "same source content hits cache");
            check(Arrays.equals(first.normalMap(), second.normalMap()), "cached normal bytes identical");
            NormalMapCache.Result other = cache.getOrGenerate(source, new NormalMapCache.Options("normal-v2", "flat=0.5"), generator);
            check(!other.fromCache() && calls.get() == 2, "options change misses");
            check(!cache.cacheKey(source, options).equals(cache.cacheKey(source, new NormalMapCache.Options("normal-v2", "flat=0.5"))),
                    "options fingerprint in key");
        });
    }

    private static void corruptAndFailure() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            NormalMapCache cache = new NormalMapCache(store);
            NormalMapCache.Options options = NormalMapCache.Options.defaults();
            byte[] source = bytes(1, 2, 3);
            AtomicInteger calls = new AtomicInteger();
            NormalMapCache.Generator generator = (src, opts) -> {
                calls.incrementAndGet();
                return bytes(7, 7, 7);
            };
            cache.getOrGenerate(source, options, generator);
            Files.write(store.kindDir(NormalMapCache.KIND).resolve(cache.cacheKey(source, options) + ".bin"), bytes(1, 2));
            check(cache.peek(source, options) == null, "corrupt cache is miss");
            NormalMapCache.Result regenerated = cache.getOrGenerate(source, options, generator);
            check(!regenerated.fromCache() && calls.get() == 2, "corrupt cache regenerated");
            byte[] source2 = bytes(4, 4);
            boolean failed = false;
            try {
                cache.getOrGenerate(source2, options, (src, opts) -> {
                    throw new IllegalStateException("generate failed");
                });
            } catch (IllegalStateException expected) {
                failed = true;
            }
            check(failed, "generator exception propagates for fallback");
            check(cache.peek(source2, options) == null, "failed generation not cached");
            check(Arrays.equals(bytes(4, 4), source2), "source unchanged after failure");
        });
    }

    private static void rollbackSourceFileAndClear() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            NormalMapCache cache = new NormalMapCache(store);
            NormalMapCache.Options options = NormalMapCache.Options.defaults();
            byte[] source = bytes(10, 20, 30, 40);
            Path sourceFile = dir.resolve("tile.png");
            Files.write(sourceFile, source);
            String beforeHash = AssetHashing.sha256Hex(sourceFile);
            NormalMapCache.Result first = cache.getOrGenerate(Files.readAllBytes(sourceFile), options,
                    (src, opts) -> bytes(5, 5, 5));
            checkEq(beforeHash, AssetHashing.sha256Hex(sourceFile), "source file untouched by cache");
            cache.regenerate(Files.readAllBytes(sourceFile), options, (src, opts) -> bytes(6, 6, 6));
            check(Arrays.equals(bytes(6, 6, 6), cache.peek(Files.readAllBytes(sourceFile), options).normalMap()),
                    "regenerate overwrites active");
            check(cache.rollback(Files.readAllBytes(sourceFile), options), "rollback succeeds");
            check(Arrays.equals(first.normalMap(), cache.peek(Files.readAllBytes(sourceFile), options).normalMap()),
                    "rollback restores first normal bytes");
            checkEq(beforeHash, AssetHashing.sha256Hex(sourceFile), "source file untouched after rollback");
            cache.cleanup();
            cache.clear();
            check(cache.peek(source, options) == null && cache.validate().validCount() == 0, "clear empties kind");
        });
    }
}
