package perf.galaxy.assets;

import static perf.galaxy.assets.AssetTestSupport.bytes;
import static perf.galaxy.assets.AssetTestSupport.check;
import static perf.galaxy.assets.AssetTestSupport.checkEq;

import java.util.Arrays;
import java.util.List;
import java.util.Set;
import perf.galaxy.test.TestRunner;

final class TextureResidencyTest {
    private TextureResidencyTest() {
    }

    static void register(final TestRunner runner) {
        runner.run("texture residency: scene pin prefetch budget and watermark trim", TextureResidencyTest::scenePinAndWatermark);
        runner.run("texture residency: access-order LRU evicts least recently used", TextureResidencyTest::lruAccessOrder);
        runner.run("texture residency: on-demand miss returns null and schedules async load", TextureResidencyTest::onDemandMissNonBlocking);
        runner.run("texture residency: duplicate content hash shares canonical key and rejects conflict", TextureResidencyTest::duplicateContentShare);
        runner.run("texture residency: format mismatch and backend failure fail open", TextureResidencyTest::formatMismatchAndFailure);
        runner.run("texture residency: unload subtracts bytes once and releases once", TextureResidencyTest::unloadBalancesBytes);
        runner.run("texture residency: reset clears state and invariants hold", TextureResidencyTest::resetAndInvariants);
    }

    static final class Backend implements TextureBackend {
        int loads;
        int releases;
        String failKey = "";
        String wrongFormatKey = "";

        @Override
        public Loaded load(TextureDescriptor descriptor) throws Exception {
            loads++;
            if (descriptor.key().equals(failKey)) {
                throw new IllegalStateException("backend load failure");
            }
            String format = descriptor.key().equals(wrongFormatKey) ? "WRONG" : descriptor.format();
            return new Loaded(format, descriptor.vramBytes(), bytes(1, 2, 3));
        }

        @Override
        public void release(Loaded loaded) {
            releases++;
        }
    }

    static final class CountingListener implements TextureResidencyManager.Listener {
        int loadFailed;
        int loadCompleted;
        int evicted;

        @Override
        public void onLoadCompleted(TextureDescriptor descriptor, long vramBytes) {
            loadCompleted++;
        }

        @Override
        public void onLoadFailed(TextureDescriptor descriptor, Throwable error) {
            loadFailed++;
        }

        @Override
        public void onEvicted(TextureDescriptor descriptor) {
            evicted++;
        }
    }

    static TextureDescriptor descriptor(String key, String hash, long vram) {
        return new TextureDescriptor(key, key + ".png", 16, 16, "RGBA8", hash, vram, Set.of("test"));
    }

    static TextureResidencyManager manager(long maxBytes, int high, int low, AssetTestSupport.ManualExecutor executor,
            TextureBackend backend, TextureResidencyManager.Listener listener) {
        return new TextureResidencyManager(new TextureResidencyManager.Policy(maxBytes, high, low), executor, backend, listener);
    }

    private static void scenePinAndWatermark() {
        AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
        Backend backend = new Backend();
        TextureResidencyManager manager = manager(1000, 80, 50, executor, backend, null);
        TextureDescriptor a = descriptor("a", "hash-a", 400);
        TextureDescriptor b = descriptor("b", "hash-b", 300);
        TextureDescriptor c = descriptor("c", "hash-c", 300);
        TextureDescriptor big = descriptor("big", "hash-big", 500);
        for (TextureDescriptor d : List.of(a, b, c, big)) {
            manager.register(d);
        }
        TextureResidencyManager.SceneActivation activation = manager.applyScene(
                new TextureResidencyManager.Scene("s1", List.of("a"), List.of("b", "big")));
        check(activation.loadScheduled().contains("a"), "required load scheduled");
        check(activation.prefetchScheduled().contains("b"), "prefetch within budget scheduled");
        check(!activation.prefetchScheduled().contains("big"), "prefetch over budget skipped");
        checkEq(700L, manager.stats().pendingLoadBytes(), "required plus prefetch pending bytes");
        checkEq(0, backend.loads, "workers deferred until executor runs");
        check(manager.lookupReady("c") == null, "on-demand miss returns null immediately");
        checkEq(1000L, manager.stats().pendingLoadBytes(), "on-demand queued bytes");
        check(manager.stats().loadingCount() == 3, "three loads pending");
        executor.runAll();
        manager.drainCompleted();
        check(manager.isResident("a"), "pinned required resident");
        check(!manager.isResident("b") && !manager.isResident("c"), "unpinned LRU entries trimmed");
        check(!manager.isResident("big") && backend.loads == 3, "skipped prefetch never loaded");
        checkEq(400L, manager.stats().residentBytes(), "resident bytes after trim");
        executor.runAll();
        manager.drainCompleted();
        TextureBackend.Loaded ready = manager.lookupReady("a");
        check(ready != null && Arrays.equals(bytes(1, 2, 3), ready.payload()), "payload preserved verbatim");
        checkEq(400L, manager.stats().residentBytes(), "resident bytes stable");
        check(manager.checkInvariants(), "invariants after trim");
    }

    private static void lruAccessOrder() {
        AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
        Backend backend = new Backend();
        TextureResidencyManager manager = manager(1000, 90, 90, executor, backend, null);
        for (TextureDescriptor d : List.of(descriptor("a", "h-a", 400), descriptor("b", "h-b", 300),
                descriptor("c", "h-c", 200), descriptor("d", "h-d", 200))) {
            manager.register(d);
        }
        manager.applyScene(new TextureResidencyManager.Scene("s", List.of(), List.of()));
        for (String key : List.of("a", "b", "c")) {
            check(manager.lookupReady(key) == null, "schedule " + key);
        }
        executor.runAll();
        manager.drainCompleted();
        checkEq(900L, manager.stats().residentBytes(), "initial resident under high watermark");
        check(manager.lookupReady("a") != null, "touch a");
        check(manager.lookupReady("b") != null, "touch b");
        check(manager.lookupReady("d") == null, "schedule d over high");
        executor.runAll();
        manager.drainCompleted();
        check(manager.isResident("a") && manager.isResident("b") && manager.isResident("d"), "touched entries kept");
        check(!manager.isResident("c"), "least recently used c evicted");
        checkEq(900L, manager.stats().residentBytes(), "trimmed to low watermark");
        check(manager.checkInvariants(), "invariants after LRU eviction");
    }

    private static void onDemandMissNonBlocking() {
        AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
        Backend backend = new Backend();
        TextureResidencyManager manager = manager(1000, 80, 50, executor, backend, null);
        manager.register(descriptor("a", "h-a", 400));
        manager.applyScene(new TextureResidencyManager.Scene("s", List.of(), List.of()));
        check(manager.lookupReady("a") == null, "first lookup misses without waiting");
        checkEq(0, backend.loads, "lookup did not run backend inline");
        checkEq(1, executor.pendingTasks(), "load queued on executor");
        checkEq(400L, manager.stats().pendingLoadBytes(), "pending bytes tracked");
        executor.runAll();
        manager.drainCompleted();
        check(manager.lookupReady("a") != null, "second lookup hits after completion");
        checkEq(1, backend.loads, "backend loaded once");
        checkEq(0L, manager.stats().pendingLoadBytes(), "pending cleared");
    }

    private static void duplicateContentShare() {
        AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
        TextureResidencyManager manager = manager(1000, 80, 50, executor, new Backend(), null);
        manager.register(descriptor("a", "same-hash", 400));
        manager.register(descriptor("dup", "same-hash", 400));
        checkEq("a", manager.canonicalKeyForHash("same-hash"), "first registered key is canonical");
        checkEq(null, manager.canonicalKeyForHash("unknown"), "unknown hash has no canonical key");
        boolean conflict = false;
        try {
            manager.register(new TextureDescriptor("a", "a.png", 16, 16, "RGBA8", "different-hash", 400, Set.of()));
        } catch (IllegalArgumentException expected) {
            conflict = true;
        }
        check(conflict, "conflicting descriptor rejected");
        checkEq(2, manager.stats().knownCount(), "descriptors registered");
    }

    private static void formatMismatchAndFailure() {
        AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
        Backend backend = new Backend();
        backend.wrongFormatKey = "bad";
        backend.failKey = "fail";
        CountingListener listener = new CountingListener();
        TextureResidencyManager manager = manager(1000, 80, 50, executor, backend, listener);
        TextureDescriptor bad = new TextureDescriptor("bad", "bad.png", 16, 16, "DDS", "h-bad", 100, Set.of());
        manager.register(bad);
        manager.register(descriptor("fail", "h-fail", 100));
        manager.applyScene(new TextureResidencyManager.Scene("s", List.of("bad", "fail"), List.of()));
        executor.runAll();
        manager.drainCompleted();
        executor.runAll();
        manager.drainCompleted();
        check(!manager.isResident("bad") && !manager.isResident("fail"), "failed loads not resident");
        checkEq(0, manager.stats().loadingCount(), "loading map cleaned");
        checkEq(0L, manager.stats().pendingLoadBytes(), "pending bytes cleaned");
        check(listener.loadFailed >= 2, "failure hooks fired");
        check(backend.releases >= 1, "mismatched loaded object released");
        check(manager.checkInvariants(), "invariants after failures");
    }

    private static void unloadBalancesBytes() {
        AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
        Backend backend = new Backend();
        CountingListener listener = new CountingListener();
        TextureResidencyManager manager = manager(1000, 80, 70, executor, backend, listener);
        manager.register(descriptor("a", "h-a", 400));
        manager.register(descriptor("b", "h-b", 300));
        manager.applyScene(new TextureResidencyManager.Scene("s", List.of("a"), List.of("b")));
        executor.runAll();
        manager.drainCompleted();
        checkEq(700L, manager.stats().residentBytes(), "both loaded resident bytes");
        check(manager.unload("a"), "unload existing key");
        check(manager.unload("a") == false, "second unload false");
        checkEq(300L, manager.stats().residentBytes(), "resident bytes subtracted once");
        checkEq(1, manager.stats().residentCount(), "one resident remains");
        checkEq(1, manager.stats().evictingCount(), "pending eviction tracked");
        executor.runAll();
        manager.drainCompleted();
        checkEq(1, backend.releases, "release called once");
        checkEq(1, listener.evicted, "evicted hook fired");
        checkEq(300L, manager.stats().residentBytes(), "other resident bytes intact");
        check(manager.isResident("b"), "unrelated resident kept");
        check(manager.checkInvariants(), "invariants after unload");
    }

    private static void resetAndInvariants() {
        AssetTestSupport.ManualExecutor executor = new AssetTestSupport.ManualExecutor();
        Backend backend = new Backend();
        TextureResidencyManager manager = manager(1000, 80, 50, executor, backend, null);
        manager.register(descriptor("a", "h-a", 400));
        check(manager.requestAsync("a"), "async request accepted");
        executor.runAll();
        manager.drainCompleted();
        check(manager.isResident("a"), "a resident before reset");
        manager.reset();
        checkEq(0, manager.stats().residentCount(), "resident cleared");
        checkEq(0L, manager.stats().residentBytes(), "bytes cleared");
        checkEq(0L, manager.stats().pendingLoadBytes(), "pending cleared");
        checkEq("none", manager.stats().sceneId(), "scene reset");
        executor.runAll();
        manager.drainCompleted();
        checkEq(1, backend.releases, "reset resident released");
        check(manager.checkInvariants(), "invariants after reset");
    }
}
