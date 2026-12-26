package perf.galaxy.assets;

import static perf.galaxy.assets.AssetTestSupport.bytes;
import static perf.galaxy.assets.AssetTestSupport.check;
import static perf.galaxy.assets.AssetTestSupport.checkEq;
import static perf.galaxy.assets.AssetTestSupport.inTemp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import perf.galaxy.test.TestRunner;

final class LaunchIndexTest {
    private static final String UNICODE_PATH = "mods/m1/\u4e2d\u6587 \u7a7a\u683c.txt";

    private LaunchIndexTest() {
    }

    static void register(final TestRunner runner) {
        runner.run("launch index: initial refresh and incremental reuse", LaunchIndexTest::initialAndIncremental);
        runner.run("launch index: removed files and force rehash", LaunchIndexTest::removedAndForceRehash);
        runner.run("launch index: unicode path roundtrip and loadReady does not scan", LaunchIndexTest::unicodeAndReadyNoScan);
        runner.run("launch index: corrupt cache and scope mismatch fall back", LaunchIndexTest::corruptAndScopeFallback);
        runner.run("launch index: warmAsync non-blocking and rollback restores previous", LaunchIndexTest::warmAsyncAndRollback);
        runner.run("launch index: validate cleanup and clear", LaunchIndexTest::maintenanceAndClear);
    }

    static Path seedGame(Path dir) throws Exception {
        Path game = dir.resolve("game");
        Files.createDirectories(game.resolve("starsector-core"));
        Files.createDirectories(game.resolve("mods/m1"));
        Files.write(game.resolve("starsector-core/a.json"), bytes(1, 2, 3));
        Files.write(game.resolve("starsector-core/b.fnt"), bytes(4, 5));
        Files.write(game.resolve("mods/m1/info.json"), bytes(6, 7, 8, 9));
        Files.write(game.resolve("mods/m1/readme.txt"), bytes(10));
        Files.write(game.resolve("mods/m1/\u4e2d\u6587 \u7a7a\u683c.txt"), bytes(11));
        Files.write(game.resolve("mods/m1/pic.png"), bytes(12));
        Files.write(game.resolve("mods/m1/old.bak.json"), bytes(13));
        return game;
    }

    private static void initialAndIncremental() {
        inTemp(dir -> {
            Path game = seedGame(dir);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            LaunchFileIndex index = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            LaunchFileIndex.RefreshResult first = index.refresh();
            checkEq(5, first.stats().totalEntries(), "only scoped extensions indexed");
            checkEq(5, first.stats().hashedFiles(), "first refresh hashes all");
            checkEq(0, first.stats().reusedHashes(), "first refresh reuses none");
            check(first.data().lookup("mods/m1/pic.png") == null, "png excluded by default scope");
            check(first.data().lookup("mods/m1/old.bak.json") == null, "bak excluded");
            check(first.stats().cacheWritten(), "cache written");
            LaunchFileIndex.RefreshResult second = index.refresh();
            checkEq(0, second.stats().hashedFiles(), "incremental hashes zero");
            checkEq(5, second.stats().reusedHashes(), "incremental reuses all");
            checkEq(0, second.stats().removedFiles(), "nothing removed");
            Path fnt = game.resolve("starsector-core/b.fnt");
            Files.write(fnt, bytes(4, 5, 6));
            Files.setLastModifiedTime(fnt, FileTime.fromMillis(Files.getLastModifiedTime(fnt).toMillis() + 5000L));
            LaunchFileIndex.RefreshResult third = index.refresh();
            checkEq(1, third.stats().hashedFiles(), "changed file rehashed");
            checkEq(4, third.stats().reusedHashes(), "unchanged files reused");
            checkEq(AssetHashing.sha256Hex(bytes(4, 5, 6)), third.data().lookup("starsector-core/b.fnt").sha256(), "changed hash updated");
        });
    }

    private static void removedAndForceRehash() {
        inTemp(dir -> {
            Path game = seedGame(dir);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            LaunchFileIndex index = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            index.refresh();
            Files.delete(game.resolve("mods/m1/readme.txt"));
            LaunchFileIndex.RefreshResult removed = index.refresh();
            checkEq(1, removed.stats().removedFiles(), "removed file counted");
            checkEq(4, removed.stats().totalEntries(), "entry removed");
            check(removed.data().lookup("mods/m1/readme.txt") == null, "removed lookup null");
            LaunchFileIndex.RefreshResult forced = index.refresh(true);
            checkEq(4, forced.stats().hashedFiles(), "force rehash hashes all");
            checkEq(0, forced.stats().reusedHashes(), "force rehash reuses none");
            checkEq(4, forced.stats().totalEntries(), "force rehash total same");
        });
    }

    private static void unicodeAndReadyNoScan() {
        inTemp(dir -> {
            Path game = seedGame(dir);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            LaunchFileIndex index = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            LaunchFileIndex.RefreshResult refreshed = index.refresh();
            LaunchIndexData.Entry unicode = refreshed.data().lookup(UNICODE_PATH);
            check(unicode != null, "unicode path roundtrips through cache");
            checkEq(AssetHashing.sha256Hex(game.resolve(UNICODE_PATH)), unicode.sha256(), "unicode entry hash");
            Files.write(game.resolve("mods/m1/new.json"), bytes(1));
            LaunchFileIndex reader = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            LaunchIndexData ready = reader.loadReady();
            check(ready != null, "ready cache loaded");
            checkEq(5, ready.size(), "loadReady did not rescan new game file");
            check(reader.lookup(UNICODE_PATH) != null, "snapshot lookup works after loadReady");
            check(reader.snapshot().lookup(UNICODE_PATH) != null, "snapshot exposes entries");
        });
    }

    private static void corruptAndScopeFallback() {
        inTemp(dir -> {
            Path game = seedGame(dir);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            LaunchFileIndex index = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            index.refresh();
            LaunchFileIndex.Scope otherScope = new LaunchFileIndex.Scope(List.of("starsector-core"), List.of(".json"), 1024);
            LaunchFileIndex other = new LaunchFileIndex(game, otherScope, store, null);
            check(other.loadReady() == null, "scope mismatch returns null");
            check(index.loadReady() != null, "scope mismatch did not remove matching cache");
            Path indexBin = store.kindDir(LaunchFileIndex.KIND).resolve(LaunchFileIndex.KEY + ".bin");
            Files.write(indexBin, bytes(1, 2, 3));
            check(new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null).loadReady() == null,
                    "corrupt cache returns null");
            LaunchFileIndex fixer = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            LaunchFileIndex.RefreshResult repaired = fixer.refresh();
            checkEq(5, repaired.stats().totalEntries(), "refresh repairs corrupt cache");
            check(new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null).loadReady() != null,
                    "repaired cache ready");
        });
    }

    private static void warmAsyncAndRollback() {
        inTemp(dir -> {
            Path game = seedGame(dir);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
            LaunchFileIndex index = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, executor);
            LaunchFileIndex.RefreshResult first = index.refresh();
            checkEq(5, first.data().size(), "first generation size");
            Files.write(game.resolve("mods/m1/new.json"), bytes(1));
            LaunchFileIndex warm = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, executor);
            check(warm.loadReady() != null, "warm reads ready generation");
            checkEq(5, warm.snapshot().size(), "snapshot initial size");
            check(warm.warmAsync(), "warmAsync accepted");
            checkEq(5, warm.snapshot().size(), "warmAsync did not run inline");
            checkEq(1, executor.pendingTasks(), "warm task queued");
            executor.runAll();
            checkEq(6, warm.snapshot().size(), "warmAsync refreshed in background");
            check(warm.rollback(), "rollback to previous generation");
            LaunchFileIndex reader = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            LaunchIndexData restored = reader.loadReady();
            check(restored != null && restored.size() == 5, "rollback restored previous index");
        });
    }

    private static void maintenanceAndClear() {
        inTemp(dir -> {
            Path game = seedGame(dir);
            AssetCacheStore store = new AssetCacheStore(dir.resolve("cache"));
            LaunchFileIndex index = new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null);
            index.refresh();
            index.refresh();
            check(index.validate().allValid(), "cache valid before cleanup");
            check(index.cleanup().totalRemoved() > 0, "cleanup removes previous generation");
            check(index.loadReady() != null, "active cache survives cleanup");
            index.clear();
            check(index.snapshot() == null, "snapshot cleared");
            check(new LaunchFileIndex(game, LaunchFileIndex.Scope.defaults(), store, null).loadReady() == null,
                    "cache removed by clear");
        });
    }
}
