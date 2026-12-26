package perf.galaxy.assets;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Scene-aware, non-blocking texture residency with VRAM watermarks, LRU eviction and async hooks.
 * It only moves original-format texture handles; no re-encoding, no pixel changes, no blocking load on caller threads.
 */
public final class TextureResidencyManager {
    /** VRAM policy: high watermark triggers async eviction down to the low watermark. */
    public static final class Policy {
        private final long maxVramBytes;
        private final int highPercent;
        private final int lowPercent;

        public Policy(long maxVramBytes, int highPercent, int lowPercent) {
            if (maxVramBytes <= 0 || highPercent <= 0 || highPercent > 100 || lowPercent <= 0 || lowPercent > highPercent) {
                throw new IllegalArgumentException("invalid residency policy");
            }
            this.maxVramBytes = maxVramBytes;
            this.highPercent = highPercent;
            this.lowPercent = lowPercent;
        }

        public static Policy defaults() {
            return new Policy(512L * 1024L * 1024L, 85, 70);
        }

        public long maxVramBytes() { return maxVramBytes; }
        public int highPercent() { return highPercent; }
        public int lowPercent() { return lowPercent; }
        public long highBytes() { return maxVramBytes * highPercent / 100L; }
        public long lowBytes() { return maxVramBytes * lowPercent / 100L; }
    }

    /** Scene view: required keys are pinned for the scene; prefetch keys are next-scene predictions. */
    public static final class Scene {
        private final String sceneId;
        private final List<String> requiredKeys;
        private final List<String> prefetchKeys;

        public Scene(String sceneId, Collection<String> requiredKeys, Collection<String> prefetchKeys) {
            if (sceneId == null || sceneId.trim().isEmpty()) {
                throw new IllegalArgumentException("sceneId");
            }
            this.sceneId = sceneId;
            this.requiredKeys = clean(requiredKeys);
            this.prefetchKeys = clean(prefetchKeys);
        }

        public String sceneId() { return sceneId; }
        public List<String> requiredKeys() { return requiredKeys; }
        public List<String> prefetchKeys() { return prefetchKeys; }

        private static List<String> clean(Collection<String> keys) {
            if (keys == null) {
                return Collections.emptyList();
            }
            LinkedHashSet<String> unique = new LinkedHashSet<>();
            for (String key : keys) {
                if (key != null && !key.trim().isEmpty()) {
                    unique.add(key);
                }
            }
            return Collections.unmodifiableList(new ArrayList<>(unique));
        }
    }

    /** Observer hooks; callbacks are invoked synchronously but never perform I/O or wait. */
    public interface Listener {
        default void onLoadScheduled(TextureDescriptor descriptor, String reason) { }
        default void onLoadCompleted(TextureDescriptor descriptor, long vramBytes) { }
        default void onLoadFailed(TextureDescriptor descriptor, Throwable error) { }
        default void onLoadDiscarded(TextureDescriptor descriptor) { }
        default void onEvictionScheduled(TextureDescriptor descriptor) { }
        default void onEvicted(TextureDescriptor descriptor) { }
        default void onEvictionFailed(TextureDescriptor descriptor, Throwable error) { }
    }

    /** Snapshot of residency state for diagnostics/tests. */
    public static final class Stats {
        private final int knownCount;
        private final int residentCount;
        private final long residentBytes;
        private final long pendingLoadBytes;
        private final int pinnedCount;
        private final int loadingCount;
        private final int evictingCount;
        private final int pendingCompletions;
        private final String sceneId;

        Stats(int knownCount, int residentCount, long residentBytes, long pendingLoadBytes, int pinnedCount,
                int loadingCount, int evictingCount, int pendingCompletions, String sceneId) {
            this.knownCount = knownCount;
            this.residentCount = residentCount;
            this.residentBytes = residentBytes;
            this.pendingLoadBytes = pendingLoadBytes;
            this.pinnedCount = pinnedCount;
            this.loadingCount = loadingCount;
            this.evictingCount = evictingCount;
            this.pendingCompletions = pendingCompletions;
            this.sceneId = sceneId;
        }

        public int knownCount() { return knownCount; }
        public int residentCount() { return residentCount; }
        public long residentBytes() { return residentBytes; }
        public long pendingLoadBytes() { return pendingLoadBytes; }
        public int pinnedCount() { return pinnedCount; }
        public int loadingCount() { return loadingCount; }
        public int evictingCount() { return evictingCount; }
        public int pendingCompletions() { return pendingCompletions; }
        public String sceneId() { return sceneId; }
    }

    /** Result of applyScene: only scheduled work, never blocking work. */
    public static final class SceneActivation {
        private final String sceneId;
        private final List<String> loadScheduled = new ArrayList<>();
        private final List<String> prefetchScheduled = new ArrayList<>();
        private final List<String> evictScheduled = new ArrayList<>();

        SceneActivation(String sceneId) {
            this.sceneId = sceneId;
        }

        public String sceneId() { return sceneId; }
        public List<String> loadScheduled() { return Collections.unmodifiableList(loadScheduled); }
        public List<String> prefetchScheduled() { return Collections.unmodifiableList(prefetchScheduled); }
        public List<String> evictScheduled() { return Collections.unmodifiableList(evictScheduled); }
    }

    private enum Kind { LOAD_OK, LOAD_FAIL, EVICT_OK, EVICT_FAIL }

    private static final class Completion {
        final Kind kind;
        final String key;
        final long generation;
        final TextureBackend.Loaded loaded;
        final Throwable error;

        Completion(Kind kind, String key, long generation, TextureBackend.Loaded loaded, Throwable error) {
            this.kind = kind;
            this.key = key;
            this.generation = generation;
            this.loaded = loaded;
            this.error = error;
        }
    }

    private final Policy policy;
    private final AsyncAssetExecutor executor;
    private final TextureBackend backend;
    private final Listener listener;
    private final Map<String, TextureDescriptor> known = new HashMap<>();
    private final Map<String, String> canonicalByHash = new HashMap<>();
    private final LinkedHashMap<String, TextureBackend.Loaded> resident = new LinkedHashMap<>(16, 0.75f, true);
    private final Set<String> pinned = new LinkedHashSet<>();
    private final Map<String, Long> loading = new HashMap<>();
    private final Set<String> evicting = new HashSet<>();
    private final ConcurrentLinkedQueue<Completion> completions = new ConcurrentLinkedQueue<>();
    private Scene scene = new Scene("none", Collections.emptyList(), Collections.emptyList());
    private long generation;
    private long residentBytes;
    private long pendingLoadBytes;

    public TextureResidencyManager(Policy policy, AsyncAssetExecutor executor, TextureBackend backend, Listener listener) {
        this.policy = Objects.requireNonNull(policy, "policy");
        this.executor = Objects.requireNonNull(executor, "executor");
        this.backend = Objects.requireNonNull(backend, "backend");
        this.listener = listener == null ? new Listener() { } : listener;
    }

    /** Registers metadata; descriptors with the same key must carry identical format/content hash. */
    public synchronized void register(TextureDescriptor descriptor) {
        Objects.requireNonNull(descriptor, "descriptor");
        TextureDescriptor existing = known.get(descriptor.key());
        if (existing != null) {
            if (!existing.equals(descriptor)) {
                throw new IllegalArgumentException("conflicting descriptor for " + descriptor.key());
            }
            return;
        }
        known.put(descriptor.key(), descriptor);
        canonicalByHash.putIfAbsent(descriptor.contentHash(), descriptor.key());
    }

    /** Returns the canonical key for identical content so duplicate textures share one residency slot. */
    public synchronized String canonicalKeyForHash(String contentHash) {
        return canonicalByHash.get(contentHash);
    }

    /** Switches scene, pins required keys, schedules required/prefetch loads and trims over-budget LRU entries. */
    public synchronized SceneActivation applyScene(Scene nextScene) {
        Objects.requireNonNull(nextScene, "scene");
        generation++;
        this.scene = nextScene;
        pinned.clear();
        pinned.addAll(nextScene.requiredKeys());
        SceneActivation activation = new SceneActivation(nextScene.sceneId());
        scheduleRequiredLocked(nextScene, generation, activation);
        schedulePrefetchLocked(nextScene, generation, activation);
        trimLocked(activation);
        return activation;
    }

    /** Non-blocking lookup; a cache miss schedules an async load and returns null so the caller uses original path. */
    public synchronized TextureBackend.Loaded lookupReady(String key) {
        TextureBackend.Loaded loaded = resident.get(key);
        if (loaded != null) {
            return loaded;
        }
        if (known.containsKey(key)) {
            scheduleLoadLocked(key, "on-demand", generation, true);
        }
        return null;
    }

    public synchronized boolean isResident(String key) {
        return resident.containsKey(key);
    }

    /** Explicit on-demand/background request; never waits for the worker. */
    public synchronized boolean requestAsync(String key) {
        return scheduleLoadLocked(key, "async-request", generation, true);
    }

    public synchronized boolean unload(String key) {
        TextureBackend.Loaded loaded = resident.get(key);
        if (loaded == null) {
            return false;
        }
        pinned.remove(key);
        return scheduleEvictLocked(key, loaded, null);
    }

    /** Drops all residency/queue state while keeping registered descriptors; used for fallback/rollback. */
    public synchronized void reset() {
        generation++;
        List<String> keys = new ArrayList<>(resident.keySet());
        for (String key : keys) {
            TextureBackend.Loaded loaded = resident.get(key);
            if (loaded != null) {
                scheduleEvictLocked(key, loaded, null);
            }
        }
        resident.clear();
        residentBytes = 0L;
        pendingLoadBytes = 0L;
        pinned.clear();
        loading.clear();
        evicting.clear();
        completions.clear();
        scene = new Scene("none", Collections.emptyList(), Collections.emptyList());
    }

    /** Applies async completions on the caller thread and performs watermark eviction; never blocks on workers. */
    public synchronized int drainCompleted() {
        int processed = 0;
        Completion completion;
        while ((completion = completions.poll()) != null) {
            processed++;
            processCompletionLocked(completion);
        }
        trimLocked(null);
        return processed;
    }

    public synchronized Stats stats() {
        return new Stats(known.size(), resident.size(), residentBytes, pendingLoadBytes, pinned.size(),
                loading.size(), evicting.size(), completions.size(), scene.sceneId());
    }

    /** Offline invariant check for tests/maintenance; does not touch workers. */
    public synchronized boolean checkInvariants() {
        long sum = 0L;
        for (Map.Entry<String, TextureBackend.Loaded> entry : resident.entrySet()) {
            if (entry.getValue().vramBytes() < 0 || evicting.contains(entry.getKey())) {
                return false;
            }
            sum += entry.getValue().vramBytes();
        }
        return sum == residentBytes && residentBytes >= 0L && pendingLoadBytes >= 0L;
    }

    private void scheduleRequiredLocked(Scene nextScene, long gen, SceneActivation activation) {
        for (String key : nextScene.requiredKeys()) {
            TextureDescriptor descriptor = known.get(key);
            if (descriptor == null) {
                continue;
            }
            if (resident.containsKey(key)) {
                resident.get(key);
                continue;
            }
            if (scheduleLoadLocked(key, "scene-required", gen, true)) {
                activation.loadScheduled.add(key);
            }
        }
    }

    private void schedulePrefetchLocked(Scene nextScene, long gen, SceneActivation activation) {
        Set<String> required = new LinkedHashSet<>(nextScene.requiredKeys());
        for (String key : nextScene.prefetchKeys()) {
            if (required.contains(key) || resident.containsKey(key) || loading.containsKey(key) || evicting.contains(key)) {
                continue;
            }
            if (scheduleLoadLocked(key, "prefetch", gen, false)) {
                activation.prefetchScheduled.add(key);
            }
        }
    }

    private boolean scheduleLoadLocked(String key, String reason, long gen, boolean force) {
        TextureDescriptor descriptor = known.get(key);
        if (descriptor == null || resident.containsKey(key) || loading.containsKey(key) || evicting.contains(key)) {
            return false;
        }
        if (!force && residentBytes + pendingLoadBytes + descriptor.vramBytes() > policy.highBytes()) {
            return false;
        }
        final String loadKey = key;
        final long loadGen = gen;
        boolean accepted = executor.submit(() -> runLoad(loadKey, descriptor, loadGen));
        if (!accepted) {
            return false;
        }
        loading.put(key, gen);
        pendingLoadBytes += descriptor.vramBytes();
        listener.onLoadScheduled(descriptor, reason);
        return true;
    }

    private void trimLocked(SceneActivation activation) {
        if (residentBytes <= policy.highBytes()) {
            return;
        }
        long target = policy.lowBytes();
        List<String> candidates = new ArrayList<>();
        long projected = residentBytes;
        for (Map.Entry<String, TextureBackend.Loaded> entry : resident.entrySet()) {
            if (projected <= target) {
                break;
            }
            if (pinned.contains(entry.getKey()) || evicting.contains(entry.getKey())) {
                continue;
            }
            candidates.add(entry.getKey());
            projected -= entry.getValue().vramBytes();
        }
        for (String key : candidates) {
            TextureBackend.Loaded loaded = resident.get(key);
            if (loaded != null) {
                scheduleEvictLocked(key, loaded, activation);
            }
        }
    }

    private boolean scheduleEvictLocked(String key, TextureBackend.Loaded loaded, SceneActivation activation) {
        final String evictKey = key;
        final long evictGen = generation;
        boolean accepted = executor.submit(() -> runRelease(evictKey, loaded, evictGen));
        if (!accepted) {
            return false;
        }
        resident.remove(key);
        residentBytes = Math.max(0L, residentBytes - loaded.vramBytes());
        evicting.add(key);
        TextureDescriptor descriptor = known.get(key);
        if (descriptor != null) {
            listener.onEvictionScheduled(descriptor);
        }
        if (activation != null) {
            activation.evictScheduled.add(key);
        }
        return true;
    }

    private void processCompletionLocked(Completion completion) {
        TextureDescriptor descriptor = known.get(completion.key);
        switch (completion.kind) {
            case LOAD_OK:
                handleLoadOkLocked(completion, descriptor);
                break;
            case LOAD_FAIL:
                handleLoadFailLocked(completion, descriptor);
                break;
            case EVICT_OK:
                evicting.remove(completion.key);
                if (descriptor != null) {
                    listener.onEvicted(descriptor);
                }
                break;
            case EVICT_FAIL:
                evicting.remove(completion.key);
                if (descriptor != null) {
                    listener.onEvictionFailed(descriptor, completion.error);
                }
                break;
            default:
                break;
        }
    }

    private void handleLoadOkLocked(Completion completion, TextureDescriptor descriptor) {
        if (descriptor == null) {
            return;
        }
        Long active = loading.get(completion.key);
        if (active == null || active.longValue() != completion.generation) {
            listener.onLoadDiscarded(descriptor);
            discardLoadedLocked(completion.loaded);
            return;
        }
        loading.remove(completion.key);
        pendingLoadBytes = Math.max(0L, pendingLoadBytes - descriptor.vramBytes());
        TextureBackend.Loaded loaded = completion.loaded;
        if (loaded == null || !descriptor.format().equals(loaded.format()) || loaded.vramBytes() < 0) {
            listener.onLoadFailed(descriptor, new IllegalStateException("loaded format mismatch for " + completion.key));
            discardLoadedLocked(loaded);
            return;
        }
        if (resident.containsKey(completion.key)) {
            discardLoadedLocked(loaded);
            return;
        }
        resident.put(completion.key, loaded);
        residentBytes += loaded.vramBytes();
        listener.onLoadCompleted(descriptor, loaded.vramBytes());
    }

    private void handleLoadFailLocked(Completion completion, TextureDescriptor descriptor) {
        Long active = loading.get(completion.key);
        if (active != null && active.longValue() == completion.generation) {
            loading.remove(completion.key);
            if (descriptor != null) {
                pendingLoadBytes = Math.max(0L, pendingLoadBytes - descriptor.vramBytes());
            }
        }
        if (descriptor != null) {
            listener.onLoadFailed(descriptor, completion.error);
        }
    }

    private void discardLoadedLocked(TextureBackend.Loaded loaded) {
        if (loaded == null) {
            return;
        }
        executor.submit(() -> {
            try {
                backend.release(loaded);
            } catch (Throwable ignored) {
                // fail-open: discard failures must never affect the game
            }
        });
    }

    private void runLoad(String key, TextureDescriptor descriptor, long gen) {
        try {
            TextureBackend.Loaded loaded = backend.load(descriptor);
            completions.add(new Completion(Kind.LOAD_OK, key, gen, loaded, null));
        } catch (Throwable failure) {
            completions.add(new Completion(Kind.LOAD_FAIL, key, gen, null, failure));
        }
    }

    private void runRelease(String key, TextureBackend.Loaded loaded, long gen) {
        try {
            backend.release(loaded);
            completions.add(new Completion(Kind.EVICT_OK, key, gen, null, null));
        } catch (Throwable failure) {
            completions.add(new Completion(Kind.EVICT_FAIL, key, gen, null, failure));
        }
    }
}
