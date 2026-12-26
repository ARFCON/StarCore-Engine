package perf.galaxy.campaign;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.campaign.CampaignEngine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import perf.galaxy.batch.BatchDiagnostics;
import perf.galaxy.batch.BatchPhase;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.config.GalaxySettings;
import perf.galaxy.parallel.PerfRuntime;

/** Aggressive engine-level EveryFrameScript parallel batch (after managers, before vanilla script loops). */
public final class AggressiveScriptBatch {
    private static final ThreadLocal<Set<EveryFrameScript>> PRE = new ThreadLocal<Set<EveryFrameScript>>();
    private static final ThreadLocal<Boolean> RUNNING = new ThreadLocal<Boolean>();
    private static volatile boolean cachedEnabled;
    private static volatile long cachedAt;

    private AggressiveScriptBatch() { }

    public static boolean enabled() {
        if (!AggressiveFleetBatch.enabled() || BatchDiagnostics.isTripped(BatchPhase.SCRIPT)) {
            cachedEnabled = false;
            cachedAt = System.currentTimeMillis();
            return false;
        }
        String override = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        if (override != null) {
            cachedEnabled = Boolean.parseBoolean(override.trim());
            cachedAt = System.currentTimeMillis();
            return cachedEnabled;
        }
        long now = System.currentTimeMillis();
        if (now - cachedAt < 1000L) return cachedEnabled;
        cachedAt = now;
        cachedEnabled = GalaxySettings.getBoolean("aggressiveScriptParallel", true);
        return cachedEnabled;
    }

    public static boolean skipIfPreAdvanced(final EveryFrameScript script) {
        if (script == null || Boolean.TRUE.equals(RUNNING.get())) return false;
        Set<EveryFrameScript> set = PRE.get();
        return set != null && set.remove(script);
    }

    public static void preAdvance(final CampaignEngine engine, final float dt) {
        PRE.remove();
        if (engine == null) return;
        runScripts(engine.getScripts(), engine.getTransientScripts(), engine.isPaused(), dt);
    }

    /** Testable collection point; enforces frozen parallel policy before any worker submission. */
    static void runScripts(final List<?> scripts, final List<?> transientScripts, final boolean paused,
                           final float dt) {
        PRE.remove();
        if (!enabled()) return;
        List<EveryFrameScript> jobs = new ArrayList<EveryFrameScript>();
        Set<EveryFrameScript> seen = Collections.newSetFromMap(new IdentityHashMap<EveryFrameScript, Boolean>());
        collect(scripts, jobs, seen, paused);
        collect(transientScripts, jobs, seen, paused);
        if (!jobs.isEmpty()) run(jobs, dt);
    }

    private static void collect(final List<?> list, final List<EveryFrameScript> jobs,
                                final Set<EveryFrameScript> seen, final boolean paused) {
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof EveryFrameScript)) continue;
            EveryFrameScript script = (EveryFrameScript) item;
            try {
                if (script.isDone()) continue;
                if (paused && !script.runWhilePaused()) continue;
                if (ScriptThreadPolicy.requiresMainThread(script)) continue;
                if (CompatRuntime.isParallelItemAllowed("campaign.script", script, script.getClass().getName())
                        && seen.add(script)) jobs.add(script);
            } catch (Throwable ignored) { }
        }
    }

    private static void run(final List<EveryFrameScript> jobs, final float dt) {
        Set<EveryFrameScript> set = Collections.newSetFromMap(new IdentityHashMap<EveryFrameScript, Boolean>());
        set.addAll(jobs);
        boolean[] done = new boolean[jobs.size()];
        int chunk = Math.max(1, Math.min(8, jobs.size() / Math.max(1, PerfRuntime.workers() * 2)));
        AtomicInteger failedIndex = new AtomicInteger(-1);
        RUNNING.set(Boolean.TRUE);
        Throwable failure = null;
        try {
            failure = PerfRuntime.forEachCatching("aggressive-script", jobs.size(), 1, chunk, index -> {
                try {
                    jobs.get(index).advance(dt);
                    done[index] = true;
                } catch (Throwable thrown) {
                    failedIndex.compareAndSet(-1, index);
                    if (thrown instanceof RuntimeException) throw (RuntimeException) thrown;
                    if (thrown instanceof Error) throw (Error) thrown;
                    throw new RuntimeException(thrown);
                }
            });
        } catch (Throwable thrown) { failure = thrown; }
        finally { RUNNING.remove(); }
        if (failure != null) isolateFailure(jobs, done, set, failedIndex.get(), failure);
        PRE.set(set);
    }

    /**
     * Isolates one failing script instead of disabling SCRIPT parallelism for the whole run:
     * the failing class is quarantined to the main thread, the failure is recorded without a
     * FALLBACK line, and any not-yet-run script stays ungated for the vanilla loop this frame.
     */
    private static void isolateFailure(final List<EveryFrameScript> jobs, final boolean[] done,
                                       final Set<EveryFrameScript> set, final int failedIndex,
                                       final Throwable failure) {
        if (failedIndex >= 0 && failedIndex < jobs.size()) {
            ScriptThreadPolicy.quarantine(jobs.get(failedIndex).getClass());
        }
        BatchDiagnostics.record("aggressive-script-isolated", BatchPhase.SCRIPT, failure);
        for (int i = 0; i < jobs.size(); i++) {
            if (!done[i]) set.remove(jobs.get(i));
        }
    }
}
