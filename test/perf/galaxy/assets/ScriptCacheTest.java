package perf.galaxy.assets;

import static perf.galaxy.assets.AssetTestSupport.bytes;
import static perf.galaxy.assets.AssetTestSupport.check;
import static perf.galaxy.assets.AssetTestSupport.checkEq;
import static perf.galaxy.assets.AssetTestSupport.inTemp;

import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import perf.galaxy.test.TestRunner;

final class ScriptCacheTest {
    private ScriptCacheTest() {
    }

    static void register(final TestRunner runner) {
        runner.run("janino cache: hit without recompile and source classpath compiler invalidation", ScriptCacheTest::hitAndInvalidation);
        runner.run("janino cache: corrupt entry falls back compile and repairs", ScriptCacheTest::corruptFallbackRepair);
        runner.run("janino cache: failed compile is not cached", ScriptCacheTest::failureNotCached);
        runner.run("janino cache: rollback restores previous classes and maintenance works", ScriptCacheTest::rollbackAndMaintenance);
    }

    static final class Compiler implements ScriptCompiler {
        int calls;

        @Override
        public CompiledScript compile(String scriptName, String source, String classpathFingerprint) throws Exception {
            calls++;
            if ("fail".equals(source)) {
                throw new IllegalStateException("compile failed");
            }
            return new CompiledScript(List.of(new CompiledScript.ClassFile("pkg.Test", bytes(1, 2, calls))));
        }
    }

    private static void hitAndInvalidation() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            JaninoScriptCache cache = new JaninoScriptCache(store, "janino-1");
            Compiler compiler = new Compiler();
            JaninoScriptCache.LoadResult first = cache.getOrCompile("s1", "source-v1", "cp1", compiler);
            check(!first.fromCache() && compiler.calls == 1, "first call compiles");
            JaninoScriptCache.LoadResult second = cache.getOrCompile("s1", "source-v1", "cp1", compiler);
            check(second.fromCache() && compiler.calls == 1, "second call hits cache");
            check(Arrays.equals(first.script().classes().get(0).bytes(), second.script().classes().get(0).bytes()),
                    "cached class bytes identical");
            check(cache.peek("s1", "source-v1", "cp1") != null, "peek reads cache only");
            cache.getOrCompile("s1", "source-v2", "cp1", compiler);
            checkEq(2, compiler.calls, "source change misses");
            cache.getOrCompile("s1", "source-v1", "cp2", compiler);
            checkEq(3, compiler.calls, "classpath change misses");
            JaninoScriptCache upgraded = new JaninoScriptCache(store, "janino-2");
            upgraded.getOrCompile("s1", "source-v1", "cp1", compiler);
            checkEq(4, compiler.calls, "compiler version change misses");
            check(cache.cacheKey("s1", "source-v1", "cp1") != upgraded.cacheKey("s1", "source-v1", "cp1"),
                    "compiler version is part of cache key");
            checkEq(4, cache.validate().validCount(), "four valid script entries");
        });
    }

    private static void corruptFallbackRepair() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            JaninoScriptCache cache = new JaninoScriptCache(store, "janino-1");
            Compiler compiler = new Compiler();
            cache.getOrCompile("s1", "src", "cp1", compiler);
            String key = cache.cacheKey("s1", "src", "cp1");
            Files.write(store.kindDir(JaninoScriptCache.KIND).resolve(key + ".bin"), bytes(9, 9));
            check(cache.peek("s1", "src", "cp1") == null, "corrupt cache is a miss");
            JaninoScriptCache.LoadResult repaired = cache.getOrCompile("s1", "src", "cp1", compiler);
            check(!repaired.fromCache() && compiler.calls == 2, "corrupt entry recompiled");
            check(cache.peek("s1", "src", "cp1") != null, "repaired entry readable");
            check(Files.exists(store.kindDir(JaninoScriptCache.KIND).resolve(key + ".bin.corrupt")),
                    "corrupt data quarantined");
        });
    }

    private static void failureNotCached() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            JaninoScriptCache cache = new JaninoScriptCache(store, "janino-1");
            Compiler compiler = new Compiler();
            boolean failed = false;
            try {
                cache.getOrCompile("bad", "fail", "cp1", compiler);
            } catch (IllegalStateException expected) {
                failed = true;
            }
            check(failed, "compiler failure propagates");
            check(cache.peek("bad", "fail", "cp1") == null, "failed compile not cached");
            check(cache.validate().validCount() == 0, "cache directory empty after failure");
        });
    }

    private static void rollbackAndMaintenance() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            JaninoScriptCache cache = new JaninoScriptCache(store, "janino-1");
            Compiler compiler = new Compiler();
            JaninoScriptCache.LoadResult v1 = cache.recompile("rb", "rb-src", "cp1", compiler);
            byte[] firstBytes = v1.script().classes().get(0).bytes();
            cache.recompile("rb", "rb-src", "cp1", compiler);
            check(cache.rollback("rb", "rb-src", "cp1"), "rollback succeeds");
            CompiledScript restored = cache.peek("rb", "rb-src", "cp1");
            check(restored != null && Arrays.equals(firstBytes, restored.classes().get(0).bytes()),
                    "rollback restored previous classes");
            cache.recompile("rb", "rb-src", "cp1", compiler);
            check(cache.cleanup().removedPrevious() >= 1, "cleanup removes previous generation");
            check(cache.validate().allValid(), "cache valid after cleanup");
            cache.clear();
            check(cache.peek("rb", "rb-src", "cp1") == null && cache.validate().validCount() == 0, "clear empties kind");
        });
    }
}
