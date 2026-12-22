package perf.galaxy.compat;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import perf.galaxy.api.BatchAdmissionHook;
import perf.galaxy.api.CompatReport;
import perf.galaxy.api.ListenerPolicy;
import perf.galaxy.api.ParallelAdmissionHook;
import perf.galaxy.api.PatchHook;
import perf.galaxy.api.RenderCommandHook;
import perf.galaxy.api.Verdict;

/**
 * Fail-open runtime facade used by the agent, converter and hot consumer points.
 * Loading is isolated: malformed files or throwing adapters never escape init. Hook callbacks are
 * invoked on the captured host main thread only; worker threads read frozen policy sets without
 * calling third-party code. Three recorded adapter faults disable that adapter's contribution and
 * rebuild the immutable snapshot with conservative policies removed.
 */
public final class CompatRuntime {
    private static final int ERROR_THRESHOLD = 3;
    private static final int MAX_HOOK_CACHE = 65536;
    private static final Thread MAIN_THREAD = Thread.currentThread();
    private static final ConcurrentHashMap<String, AtomicInteger> ERRORS = new ConcurrentHashMap<String, AtomicInteger>();
    private static final ConcurrentHashMap<String, Verdict> HOOK_CACHE = new ConcurrentHashMap<String, Verdict>();
    private static final AtomicBoolean WORKER_WARNED = new AtomicBoolean(false);
    private static volatile CompatSnapshot SNAPSHOT = CompatSnapshot.empty(CompatMode.DEFAULT.key);
    private static volatile Consumer<String> logSink = line -> { };

    private CompatRuntime() {
    }

    /** Agent entry point. Reads -Dstarsector.galaxy.compat and resolves the mods directory safely. */
    public static void initFromSystem() {
        CompatMode mode = CompatMode.parse(System.getProperty("starsector.galaxy.compat", "default"));
        Path modsDir = null;
        try {
            String explicit = System.getProperty("starsector.galaxy.modsDir");
            if (explicit != null && !explicit.trim().isEmpty()) {
                modsDir = Paths.get(explicit.trim()).toAbsolutePath().normalize();
            } else {
                Path cwd = Paths.get("").toAbsolutePath().normalize();
                Path candidate = cwd.resolve("mods");
                if (Files.isDirectory(candidate)) {
                    modsDir = candidate;
                } else {
                    candidate = cwd.resolve("..").resolve("mods").normalize();
                    if (Files.isDirectory(candidate)) modsDir = candidate;
                }
            }
        } catch (RuntimeException failure) {
            log("COMPAT_WARN mods directory resolution failed: " + CompatManager.safe(failure));
        }
        initForDirectory(modsDir, mode, null);
    }

    /**
     * Deterministic entry used by converter and offline tests. Passing a null log sink keeps the
     * current sink; init always replaces the snapshot and clears hook caches/error counters.
     */
    public static void initForDirectory(Path modsDir, CompatMode mode, Consumer<String> log) {
        if (log != null) logSink = log;
        CompatMode effectiveMode = mode == null ? CompatMode.DEFAULT : mode;
        unregisterAll("RELOAD");
        log("COMPAT_LIFECYCLE event=reload mode=" + effectiveMode.key);
        HOOK_CACHE.clear();
        ERRORS.clear();
        WORKER_WARNED.set(false);
        CompatSnapshot loaded;
        try {
            loaded = CompatManager.load(effectiveMode, modsDir, line -> log(line));
        } catch (Throwable failure) {
            log("COMPAT_ERROR stage=load error=" + CompatManager.safe(failure));
            loaded = CompatSnapshot.empty(effectiveMode.key);
        }
        SNAPSHOT = loaded;
        log("COMPAT_BEGIN mode=" + effectiveMode.key);
        for (String line : loaded.report().toLines()) log("COMPAT " + line);
    }

    /** Test/offline reset: empty snapshot, no-op sink, clean caches. */
    public static void resetForTests() {
        unregisterAll("RESET");
        SNAPSHOT = CompatSnapshot.empty(CompatMode.DEFAULT.key);
        logSink = line -> { };
        HOOK_CACHE.clear();
        ERRORS.clear();
        WORKER_WARNED.set(false);
    }

    public static void setLogSink(Consumer<String> sink) {
        logSink = sink == null ? line -> { } : sink;
    }

    public static void log(String line) {
        try {
            logSink.accept(line);
        } catch (Throwable ignored) {
            // Logging must never affect game flow.
        }
    }

    static CompatSnapshot snapshot() {
        return SNAPSHOT;
    }

    public static CompatReport currentReport() {
        return SNAPSHOT.report();
    }

    public static String mode() {
        return SNAPSHOT.mode;
    }

    public static boolean isFeatureEnabled(String featureId) {
        return SNAPSHOT.isFeatureEnabled(featureId);
    }

    public static boolean isYielded(String featureId) {
        return SNAPSHOT.isYielded(featureId);
    }

    public static String yieldedBy(String featureId) {
        return SNAPSHOT.yielder(featureId);
    }

    public static String featureState(String featureId) {
        return SNAPSHOT.featureState(featureId);
    }

    public static boolean isCampaignParallelYielded() {
        return SNAPSHOT.isYielded("campaign.parallel");
    }

    public static boolean isMarketParallelYielded() {
        return SNAPSHOT.isYielded("campaign.market.parallel");
    }

    /** True when campaign batching must not run for the stage/phase under frozen compat rules. */
    public static boolean isBatchDenied(String stage, String phase) {
        return SNAPSHOT.isBatchDenied(stage, phase);
    }

    public static boolean isTransformerDisabled(String transformerId) {
        return SNAPSHOT.isTransformDisabled(transformerId);
    }

    public static boolean isPatchDisabled(String patchId) {
        return SNAPSHOT.isPatchDisabled(patchId);
    }

    public static String patchYielder(String patchId) {
        return SNAPSHOT.patchYielder(patchId);
    }

    public static String patchDisabledBy(String patchId) {
        return SNAPSHOT.patchDisabledBy(patchId);
    }

    public static boolean isRenderClassDenied(String className) {
        return SNAPSHOT.isRenderClassDenied(className);
    }

    public static boolean hasRenderClassDenies() {
        return !SNAPSHOT.renderDeny.isEmpty();
    }

    public static boolean isParallelDenied(String className) {
        return SNAPSHOT.isParallelDenied(className);
    }

    public static boolean isParallelMainThreadOnly(String className) {
        return SNAPSHOT.isParallelMainThreadOnly(className);
    }

    public static boolean isParallelAllowed(String className) {
        return SNAPSHOT.isParallelAllowed(className);
    }

    public static ListenerPolicy listenerPolicy() {
        return SNAPSHOT.listenerPolicy;
    }

    public static int maxLanes() {
        return SNAPSHOT.maxLanes;
    }

    public static boolean mergeMarketSuggestion() {
        return SNAPSHOT.mergeMarketSuggestion;
    }

    /** Per-item parallel admission used at aggregation points on the main thread. */
    public static boolean isParallelItemAllowed(String phase, Object item, String className) {
        try {
            return admitParallel(phase, item, className) != Verdict.DENY;
        } catch (Throwable failure) {
            return true;
        }
    }

    /** Main-thread admission decision for a parallel item. DENY means run serial on the main thread. */
    public static Verdict admitParallel(String phase, Object item, String className) {
        CompatSnapshot s = SNAPSHOT;
        if (className != null && !s.isParallelAllowed(className)) return Verdict.DENY;
        if (!s.hasHooks) return Verdict.DEFAULT;
        if (!onMainThread("parallel")) return Verdict.DEFAULT;
        String key = "par|" + phase + "|" + className;
        Verdict cached = HOOK_CACHE.get(key);
        if (cached != null) return cached;
        boolean deny = false;
        for (CompatContribution c : s.contributions) {
            if (c.hooks == null) continue;
            ParallelAdmissionHook hook = c.hooks.parallel();
            if (hook == null) continue;
            try {
                Verdict verdict = hook.admit(phase, item, className);
                if (verdict == null || verdict == Verdict.DENY) deny = true;
            } catch (Throwable failure) {
                adapterFault(c.ownerId, "parallelHook", failure);
                deny = true;
            }
        }
        Verdict result = deny ? Verdict.DENY : Verdict.DEFAULT;
        cache(key, result);
        return result;
    }

    public static Verdict admitBatch(String stage, String phase, List<?> items) {
        CompatSnapshot s = SNAPSHOT;
        if (s.isBatchDenied(stage, phase)) return Verdict.DENY;
        if (!s.hasHooks) return Verdict.DEFAULT;
        if (!onMainThread("batch")) return Verdict.DEFAULT;
        String key = "bat|" + stage + "|" + phase;
        Verdict cached = HOOK_CACHE.get(key);
        if (cached != null) return cached;
        boolean deny = false;
        for (CompatContribution c : s.contributions) {
            if (c.hooks == null) continue;
            BatchAdmissionHook hook = c.hooks.batch();
            if (hook == null) continue;
            try {
                Verdict verdict = hook.admit(stage, phase, items);
                if (verdict == null || verdict == Verdict.DENY) deny = true;
            } catch (Throwable failure) {
                adapterFault(c.ownerId, "batchHook", failure);
                deny = true;
            }
        }
        Verdict result = deny ? Verdict.DENY : Verdict.DEFAULT;
        cache(key, result);
        return result;
    }

    public static Verdict allowRenderCommand(String className) {
        CompatSnapshot s = SNAPSHOT;
        if (className != null && s.isRenderClassDenied(className)) return Verdict.DENY;
        if (!s.hasHooks) return Verdict.DEFAULT;
        if (!onMainThread("render")) return Verdict.DEFAULT;
        String key = "ren|" + className;
        Verdict cached = HOOK_CACHE.get(key);
        if (cached != null) return cached;
        boolean deny = false;
        for (CompatContribution c : s.contributions) {
            if (c.hooks == null) continue;
            RenderCommandHook hook = c.hooks.render();
            if (hook == null) continue;
            try {
                Verdict verdict = hook.admit(className);
                if (verdict == null || verdict == Verdict.DENY) deny = true;
            } catch (Throwable failure) {
                adapterFault(c.ownerId, "renderHook", failure);
                deny = true;
            }
        }
        Verdict result = deny ? Verdict.DENY : Verdict.DEFAULT;
        cache(key, result);
        return result;
    }

    public static Verdict allowPatch(String patchId, String className) {
        CompatSnapshot s = SNAPSHOT;
        if (s.hasHooks) {
            if (!onMainThread("patch")) return Verdict.DEFAULT;
            String key = "pat|" + patchId + "|" + className;
            Verdict cached = HOOK_CACHE.get(key);
            if (cached != null) return cached;
            boolean deny = false;
            for (CompatContribution c : s.contributions) {
                if (c.hooks == null) continue;
                PatchHook hook = c.hooks.patch();
                if (hook == null) continue;
                try {
                    Verdict verdict = hook.allow(patchId, className);
                    if (verdict == null || verdict == Verdict.DENY) deny = true;
                } catch (Throwable failure) {
                    adapterFault(c.ownerId, "patchHook", failure);
                    deny = true;
                }
            }
            Verdict result = deny ? Verdict.DENY : Verdict.DEFAULT;
            cache(key, result);
            return result;
        }
        return Verdict.DEFAULT;
    }

    private static boolean onMainThread(String hookType) {
        if (Thread.currentThread() == MAIN_THREAD) return true;
        if (WORKER_WARNED.compareAndSet(false, true)) {
            log("COMPAT_WORKER_HOOK_IGNORED hook=" + hookType + " reason=non-main-thread");
        }
        return false;
    }

    private static void cache(String key, Verdict verdict) {
        if (HOOK_CACHE.size() < MAX_HOOK_CACHE) HOOK_CACHE.putIfAbsent(key, verdict);
    }

    private static void adapterFault(String ownerId, String method, Throwable failure) {
        int count = ERRORS.computeIfAbsent(ownerId, k -> new AtomicInteger()).incrementAndGet();
        log("COMPAT_ADAPTER_ERROR id=" + ownerId + " method=" + method + " count=" + count + " error="
                + CompatManager.safe(failure));
        if (count >= ERROR_THRESHOLD) disableOwner(ownerId, count);
    }

    private static synchronized void disableOwner(String ownerId, int count) {
        CompatSnapshot current = SNAPSHOT;
        if (current.disabledOwners.contains(ownerId)) return;
        for (CompatContribution c : current.contributions) {
            if (c.adapter && c.ownerId.equals(ownerId) && c.adapterInstance != null) {
                notifyUnregister(c, "ADAPTER_DISABLED_AFTER_ERRORS");
            }
        }
        CompatSnapshot next = current.withDisabled(ownerId, "ADAPTER_DISABLED_AFTER_ERRORS");
        SNAPSHOT = next;
        HOOK_CACHE.clear();
        log("ADAPTER_DISABLED_AFTER_ERRORS id=" + ownerId + " count=" + count + " reason=threshold");
        for (String line : next.report().toLines()) log("COMPAT " + line);
    }

    private static void unregisterAll(String reason) {
        CompatSnapshot current = SNAPSHOT;
        for (CompatContribution c : current.contributions) {
            if (c.adapter && c.adapterInstance != null) notifyUnregister(c, reason);
        }
    }

    private static void notifyUnregister(CompatContribution c, String reason) {
        try {
            c.adapterInstance.onUnregister(c.host);
            log("COMPAT_LIFECYCLE event=onUnregister id=" + c.ownerId + " reason=" + reason);
        } catch (Throwable failure) {
            log("COMPAT_ADAPTER_ERROR id=" + c.ownerId + " method=onUnregister count=1 error="
                    + CompatManager.safe(failure));
        }
    }

    /** Effective agent-side feature state: combines frozen compat state with host property switches. */
    public static List<String> effectiveFeatureLines(Map<String, Boolean> hostFlags) {
        List<String> lines = new ArrayList<String>();
        CompatSnapshot s = SNAPSHOT;
        for (String id : perf.galaxy.api.FeatureIds.all()) {
            String state = s.featureState(id);
            Boolean flag = hostFlags.get(id);
            if ("ENABLED".equals(state) && Boolean.FALSE.equals(flag)) state = "DISABLED_HOST";
            lines.add("COMPAT_FEATURE " + id + "=" + state);
        }
        return lines;
    }
}
