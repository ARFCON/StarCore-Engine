package perf.galaxy.campaign;

import com.fs.starfarer.api.campaign.FactionAPI;
import com.fs.starfarer.campaign.CampaignEngine;
import com.fs.starfarer.campaign.Faction;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import perf.galaxy.batch.BatchPhase;
import perf.galaxy.batch.BatchDiagnostics;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.batch.FrameBatch;
import perf.galaxy.batch.FrameStage;
import perf.galaxy.config.GalaxySettings;

/** Parallelizes CampaignEngine's Faction.advance loop across factions. */
public final class AggressiveFactionBatch {
    private static final ThreadLocal<FactionScratch> SCRATCH = ThreadLocal.withInitial(FactionScratch::new);

    private static final class FactionScratch {
        final ArrayList<Faction> jobs = new ArrayList<Faction>(32);
        final Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<Object, Boolean>());
    }

    private static volatile boolean cachedEnabled;
    private static volatile long cachedAt;

    private AggressiveFactionBatch() { }

    public static boolean enabled() {
        if (!AggressiveFleetBatch.enabled() || BatchDiagnostics.isTripped(BatchPhase.FACTION)) {
            cachedEnabled = false;
            cachedAt = System.currentTimeMillis();
            return false;
        }
        String override = System.getProperty("starsector.galaxy.aggressiveManagerParallel");
        if (override != null) {
            cachedEnabled = Boolean.parseBoolean(override.trim());
            cachedAt = System.currentTimeMillis();
            return cachedEnabled;
        }
        long now = System.currentTimeMillis();
        if (now - cachedAt < 1000L) return cachedEnabled;
        cachedAt = now;
        cachedEnabled = GalaxySettings.getBoolean("aggressiveManagerParallel", true);
        return cachedEnabled;
    }

    public static boolean skipIfPreAdvanced(final Object faction) {
        return FrameBatch.skipPreAdvanced(BatchPhase.FACTION, faction);
    }

    public static void preAdvance(final float dt) {
        FrameBatch.clearGate(BatchPhase.FACTION);
        if (!enabled()) return;
        CampaignEngine engine = CampaignEngine.getInstance();
        if (engine == null || engine.isPaused() || engine.getFactionManager() == null) return;
        float days = dt; // CampaignEngine already adjusts paused dt to 0; helper is called before loop
        FactionScratch scratch = SCRATCH.get();
        scratch.jobs.clear(); scratch.seen.clear();
        List<Faction> jobs = scratch.jobs;
        Set<Object> seen = scratch.seen;
        try {
            List<?> factions = engine.getFactionManager().getAllFactions();
            if (factions == null) return;
            for (Object item : factions) {
                if (!(item instanceof Faction)) continue;
                Faction faction = (Faction) item;
                if (CompatRuntime.isParallelItemAllowed("campaign.faction", faction, faction.getClass().getName())
                        && seen.add(faction)) jobs.add(faction);
            }
        } catch (Throwable ignored) { return; }
        if (!jobs.isEmpty()) {
            FrameBatch.add(FrameStage.FACTION, BatchPhase.FACTION, jobs, index -> jobs.get(index).advance(days));
            FrameBatch.commitFaction();
        }
    }

}
