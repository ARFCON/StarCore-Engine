package perf.galaxy.campaign;

import com.fs.starfarer.api.EveryFrameScript;
import com.fs.starfarer.campaign.CampaignEngine;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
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
        long now = System.currentTimeMillis();
        if (now - cachedAt < 1000L) return cachedEnabled;
        cachedAt = now;
        boolean value = AggressiveFleetBatch.enabled() && GalaxySettings.getBoolean("aggressiveScriptParallel", false);
        String override = System.getProperty("starsector.galaxy.aggressiveScriptParallel");
        if (override != null) value = value && Boolean.parseBoolean(override.trim());
        cachedEnabled = value;
        return value;
    }

    public static boolean skipIfPreAdvanced(final EveryFrameScript script) {
        if (script == null || Boolean.TRUE.equals(RUNNING.get())) return false;
        Set<EveryFrameScript> set = PRE.get();
        return set != null && set.remove(script);
    }

    public static void preAdvance(final CampaignEngine engine, final float dt) {
        PRE.remove();
        if (engine == null || !enabled()) return;
        List<EveryFrameScript> jobs = new ArrayList<EveryFrameScript>();
        Set<EveryFrameScript> seen = Collections.newSetFromMap(new IdentityHashMap<EveryFrameScript, Boolean>());
        boolean paused = engine.isPaused();
        collect(engine.getScripts(), jobs, seen, paused);
        collect(engine.getTransientScripts(), jobs, seen, paused);
        if (!jobs.isEmpty()) run(jobs, dt);
    }

    private static void collect(final List<?> list, final List<EveryFrameScript> jobs, final Set<EveryFrameScript> seen, final boolean paused) {
        if (list == null) return;
        for (Object item : list) {
            if (!(item instanceof EveryFrameScript)) continue;
            EveryFrameScript script = (EveryFrameScript) item;
            try {
                if (script.isDone()) continue;
                if (paused && !script.runWhilePaused()) continue;
                if (seen.add(script)) jobs.add(script);
            } catch (Throwable ignored) { }
        }
    }

    private static void run(final List<EveryFrameScript> jobs, final float dt) {
        Set<EveryFrameScript> set = Collections.newSetFromMap(new IdentityHashMap<EveryFrameScript, Boolean>());
        set.addAll(jobs);
        boolean[] done = new boolean[jobs.size()];
        int chunk = Math.max(1, Math.min(8, jobs.size() / Math.max(1, PerfRuntime.workers() * 2)));
        RUNNING.set(Boolean.TRUE);
        Throwable failure = null;
        try {
            failure = PerfRuntime.forEachCatching("aggressive-script", jobs.size(), 1, chunk, index -> {
                jobs.get(index).advance(dt);
                done[index] = true;
            });
        } catch (Throwable thrown) { failure = thrown; }
        finally { RUNNING.remove(); }
        if (failure != null) for (int i = 0; i < jobs.size(); i++) if (!done[i]) set.remove(jobs.get(i));
        PRE.set(set);
    }
}
