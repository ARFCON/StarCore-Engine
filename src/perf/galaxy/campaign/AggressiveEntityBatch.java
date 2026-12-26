package perf.galaxy.campaign;

import com.fs.starfarer.campaign.BaseLocation;
import com.fs.starfarer.campaign.CampaignEntity;
import com.fs.starfarer.campaign.CampaignTerrain;
import com.fs.starfarer.campaign.CustomCampaignEntity;
import com.fs.starfarer.campaign.fleet.CampaignFleet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import perf.galaxy.batch.BatchDiagnostics;
import perf.galaxy.batch.BatchPhase;
import perf.galaxy.batch.FrameBatch;
import perf.galaxy.batch.FrameStage;
import perf.galaxy.batch.ParallelLocks;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.config.GalaxySettings;

/** Aggressive non-fleet entity advance batch; CampaignFleet remains owned by AggressiveFleetBatch. */
public final class AggressiveEntityBatch {
    private static final ThreadLocal<Boolean> CROSS = new ThreadLocal<Boolean>();
    private static final ThreadLocal<EntityScratch> SCRATCH = ThreadLocal.withInitial(EntityScratch::new);

    private static final class EntityScratch {
        final ArrayList<CampaignEntity> jobs = new ArrayList<CampaignEntity>(64);
        final Set<CampaignEntity> seen = Collections.newSetFromMap(new IdentityHashMap<CampaignEntity, Boolean>());
    }
    private static volatile boolean cachedEnabled;
    private static volatile long cachedAt;

    private AggressiveEntityBatch() { }

    public static boolean enabled() {
        if (!AggressiveFleetBatch.enabled()) {
            cachedEnabled = false;
            cachedAt = System.currentTimeMillis();
            return false;
        }
        String override = System.getProperty("starsector.galaxy.aggressiveEntityParallel");
        if (override != null) {
            cachedEnabled = Boolean.parseBoolean(override.trim());
            cachedAt = System.currentTimeMillis();
            return cachedEnabled;
        }
        long now = System.currentTimeMillis();
        if (now - cachedAt < 1000L) return cachedEnabled;
        cachedAt = now;
        cachedEnabled = GalaxySettings.getBoolean("aggressiveEntityParallel", true);
        return cachedEnabled;
    }

    public static boolean skipIfPreAdvanced(final CampaignEntity entity) {
        return FrameBatch.skipPreAdvanced(BatchPhase.ENTITY, entity);
    }

    /**
     * Terrain plugins (vanilla and mods such as MagicLib asteroid belts/fields) mutate the shared
     * BaseLocation object repository, LayeredRenderer and Memory while advancing; keep them on the
     * main thread so parallel fleet AI / entity jobs never race those structures.
     */
    static boolean isParallelCandidateType(final Class<?> entityClass) {
        if (entityClass == null) return false;
        if (CampaignTerrain.class.isAssignableFrom(entityClass)) return false;
        if (CampaignFleet.class.isAssignableFrom(entityClass)) return false;
        // Custom campaign entities run mod plugins (e.g. Ship Mastery's concealed probe) that may
        // lazily load GPU textures; keep them on the main thread so GL context is always valid.
        if (CustomCampaignEntity.class.isAssignableFrom(entityClass)) return false;
        return true;
    }

    public static void preAdvanceEntities(final BaseLocation location, final float dt) {
        if (Boolean.TRUE.equals(CROSS.get())) return;
        FrameBatch.clearGate(BatchPhase.ENTITY);
        if (location == null || !enabled() || BatchDiagnostics.isTripped(BatchPhase.ENTITY)) return;
        EntityScratch scratch = SCRATCH.get();
        List<CampaignEntity> jobs = collect(Collections.singletonList(location), scratch);
        if (!jobs.isEmpty()) FrameBatch.addWithMainRetry(FrameStage.CURRENT_LOCATION, BatchPhase.ENTITY, jobs, index -> advanceEntity(jobs.get(index), dt));
    }

    public static void preAdvanceDueLocations(final List<BaseLocation> locations, final float dt) {
        if (locations == null || locations.isEmpty() || !enabled() || BatchDiagnostics.isTripped(BatchPhase.ENTITY)) return;
        FrameBatch.clearGate(BatchPhase.ENTITY);
        EntityScratch scratch = SCRATCH.get();
        List<CampaignEntity> jobs = collect(locations, scratch);
        if (!jobs.isEmpty()) FrameBatch.addWithMainRetry(FrameStage.DUE_LOCATIONS, BatchPhase.ENTITY, jobs, index -> advanceEntity(jobs.get(index), dt));
        CROSS.set(Boolean.TRUE);
    }

    private static void advanceEntity(final CampaignEntity entity, final float dt) {
        if (entity == null) return;
        Object owner = entity.getContainingLocation();
        ParallelLocks.run(owner == null ? entity : owner, () -> entity.advance(dt));
    }

    public static void finishEntities() {
        if (Boolean.TRUE.equals(CROSS.get())) return;
        FrameBatch.clearGate(BatchPhase.ENTITY);
    }

    public static void finishDueLocations() {
        CROSS.remove();
        FrameBatch.clearGate(BatchPhase.ENTITY);
    }

    private static List<CampaignEntity> collect(final List<BaseLocation> locations, final EntityScratch scratch) {
        scratch.jobs.clear(); scratch.seen.clear();
        for (BaseLocation location : locations) {
            try {
                List<?> entities = location == null || location.getObjects() == null ? null : location.getObjects().getList(CampaignEntity.class);
                if (entities == null) continue;
                for (Object item : entities) {
                    if (item instanceof CampaignEntity) {
                        CampaignEntity entity = (CampaignEntity) item;
                        if (isParallelCandidateType(entity.getClass())
                                && CompatRuntime.isParallelItemAllowed("campaign.entity", entity, entity.getClass().getName())
                                && scratch.seen.add(entity)) scratch.jobs.add(entity);
                    }
                }
            } catch (Throwable ignored) { }
        }
        return scratch.jobs;
    }

}
