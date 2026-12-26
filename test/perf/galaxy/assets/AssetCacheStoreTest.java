package perf.galaxy.assets;

import static perf.galaxy.assets.AssetTestSupport.bytes;
import static perf.galaxy.assets.AssetTestSupport.check;
import static perf.galaxy.assets.AssetTestSupport.checkEq;
import static perf.galaxy.assets.AssetTestSupport.inTemp;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import perf.galaxy.test.TestRunner;

final class AssetCacheStoreTest {
    private AssetCacheStoreTest() {
    }

    static void register(final TestRunner runner) {
        runner.run("assets cache: write read verify and required attributes", AssetCacheStoreTest::writeReadAttributes);
        runner.run("assets cache: overwrite keeps previous and rollback restores", AssetCacheStoreTest::rollbackPrevious);
        runner.run("assets cache: corrupt entry quarantined and rewrite repairs", AssetCacheStoreTest::corruptQuarantineRepair);
        runner.run("assets cache: cleanup removes debris and keeps valid entries", AssetCacheStoreTest::cleanupKeepsValid);
        runner.run("assets cache: clear removes kind directory entries", AssetCacheStoreTest::clearKind);
    }

    private static Map<String, String> attrs() {
        Map<String, String> attrs = new HashMap<>();
        attrs.put("schema", "1");
        attrs.put("scopeId", "scope-1");
        return attrs;
    }

    private static void writeReadAttributes() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            check(store.writeEntry("index", "k1", bytes(1, 2, 3), attrs()), "write");
            AssetCacheStore.Entry entry = store.readEntry("index", "k1", true, Map.of("scopeId", "scope-1"));
            check(entry != null, "read hit");
            check(Arrays.equals(bytes(1, 2, 3), entry.data()), "data roundtrip");
            checkEq("scope-1", entry.attribute("scopeId"), "attribute stored");
            checkEq(3, entry.size(), "entry size");
            checkEq(AssetHashing.sha256Hex(bytes(1, 2, 3)), entry.sha256(), "entry sha");
            check(store.readEntry("index", "k1", true, Map.of("scopeId", "other")) == null, "attribute mismatch is miss");
            check(Files.exists(store.kindDir("index").resolve("k1.bin")), "attribute miss does not quarantine");
            check(store.readEntry("index", "missing", true) == null, "missing key miss");
            check(store.validate("index").allValid(), "validation clean");
        });
    }

    private static void rollbackPrevious() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            check(store.rollback("index", "k1") == false, "rollback without previous false");
            check(store.writeEntry("index", "k1", bytes(1, 2, 3), attrs()), "first write");
            check(store.writeEntry("index", "k1", bytes(4, 5), attrs()), "second write");
            check(Arrays.equals(bytes(4, 5), store.readEntry("index", "k1", true).data()), "active is new");
            check(store.rollback("index", "k1"), "rollback succeeds");
            check(Arrays.equals(bytes(1, 2, 3), store.readEntry("index", "k1", true).data()), "active restored");
            check(store.rollback("index", "k1") == false, "previous consumed");
        });
    }

    private static void corruptQuarantineRepair() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            check(store.writeEntry("janino", "k1", bytes(1, 2, 3), attrs()), "write");
            Path bin = store.kindDir("janino").resolve("k1.bin");
            Files.write(bin, bytes(9, 9, 9));
            check(store.readEntry("janino", "k1", true) == null, "corrupt sha returns null");
            check(Files.exists(store.kindDir("janino").resolve("k1.bin.corrupt")), "corrupt bin quarantined");
            check(store.writeEntry("janino", "k1", bytes(7), attrs()), "rewrite after corrupt");
            check(Arrays.equals(bytes(7), store.readEntry("janino", "k1", true).data()), "repaired value");
            check(store.validate("janino").allValid(), "validate after repair");
        });
    }

    private static void cleanupKeepsValid() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            check(store.writeEntry("normal", "k1", bytes(5, 6), attrs()), "write valid");
            Path dirPath = store.kindDir("normal");
            Files.write(dirPath.resolve("orphan.bin"), bytes(1));
            Files.write(dirPath.resolve("meta-only.meta"), bytes(1));
            Files.write(dirPath.resolve("x.tmp-1"), bytes(1));
            Files.write(dirPath.resolve("old.corrupt"), bytes(1));
            Files.write(dirPath.resolve("k1.bin.prev"), bytes(1));
            Files.write(dirPath.resolve("k1.meta.prev"), bytes(1));
            CacheCleanupReport report = store.cleanup("normal");
            check(report.totalRemoved() > 0, "cleanup removed debris");
            check(report.removedTemp() >= 1, "temp removed");
            check(report.removedPrevious() >= 2, "previous removed");
            check(report.removedOrphans() >= 1, "orphan removed");
            check(!Files.exists(dirPath.resolve("orphan.bin")), "orphan file deleted");
            check(!Files.exists(dirPath.resolve("meta-only.meta")), "meta-only file deleted");
            check(!Files.exists(dirPath.resolve("old.corrupt")), "corrupt debris deleted");
            check(store.readEntry("normal", "k1", true) != null, "valid entry kept");
            CacheValidationReport validation = store.validate("normal");
            check(validation.allValid() && validation.validCount() == 1, "only valid remains");
        });
    }

    private static void clearKind() {
        inTemp(dir -> {
            AssetCacheStore store = new AssetCacheStore(dir);
            check(store.writeEntry("font", "k1", bytes(1), attrs()), "font write");
            check(store.writeEntry("index", "k1", bytes(2), attrs()), "index write");
            store.clear("font");
            check(store.validate("font").validCount() == 0, "font cleared");
            check(store.readEntry("index", "k1", true) != null, "other kind untouched");
        });
    }
}
