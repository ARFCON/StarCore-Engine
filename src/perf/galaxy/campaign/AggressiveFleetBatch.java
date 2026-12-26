package perf.galaxy.campaign;

import com.fs.starfarer.campaign.BaseLocation;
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
import perf.galaxy.parallel.PerfRuntime;

/**
 * OPT-IN aggressive campaign batch: runs non-player CampaignFleet.advance (including mod AI,
 * hullmod advanceInCampaign and fleet scripts) on PerfRuntime workers before BaseLocation's
 * entity loop; the loop skips pre-advanced fleets. Default OFF; mod callbacks leave the main
 * thread only when aggressiveCampaignParallel=true. On worker failure unfinished fleets fall
 * back to the normal main-thread path. This trades mod thread-safety for speed and is experimental.
 */
public final class AggressiveFleetBatch {
    private static final ThreadLocal<Boolean> CROSS_DUE = new ThreadLocal<Boolean>();
    private static final ThreadLocal<FleetScratch> SCRATCH = ThreadLocal.withInitial(FleetScratch::new);

    private static final class FleetScratch {
        final ArrayList<CampaignFleet> jobs = new ArrayList<CampaignFleet>(64);
        final Set<CampaignFleet> seen = Collections.newSetFromMap(new IdentityHashMap<CampaignFleet, Boolean>());
    }

    private AggressiveFleetBatch() {
    }

    private static volatile boolean cachedEnabled;
    private static volatile long cachedCheckedAt;

    static boolean enabled() {
        if (!FrameBatch.enabled() || CompatRuntime.isCampaignParallelYielded()) {
            cachedEnabled = false;
            cachedCheckedAt = System.currentTimeMillis();
            return false;
        }
        String override = System.getProperty("starsector.galaxy.aggressiveCampaignParallel");
        if (override != null) {
            boolean forced = Boolean.parseBoolean(override.trim());
            cachedEnabled = forced;
            cachedCheckedAt = System.currentTimeMillis();
            return forced;
        }
        long now = System.currentTimeMillis();
        if (now - cachedCheckedAt < 1000L) return cachedEnabled;
        cachedCheckedAt = now;
        boolean value = false;
        try {
            java.nio.file.Path config = externalConfigFile();
            if (config != null && java.nio.file.Files.isRegularFile(config)) {
                java.util.Properties properties = new java.util.Properties();
                try (java.io.InputStream input = java.nio.file.Files.newInputStream(config)) { properties.load(input); }
                String text = properties.getProperty("aggressiveCampaignParallel");
                value = text != null ? Boolean.parseBoolean(text.trim()) : GalaxySettings.getBoolean("aggressiveCampaignParallel", true);
            } else {
                value = GalaxySettings.getBoolean("aggressiveCampaignParallel", true);
            }
        } catch (Throwable failure) { value = false; }
        cachedEnabled = value;
        return value;
    }

    private static java.nio.file.Path externalConfigFile() {
        try {
            String explicit = System.getProperty("starsector.galaxy.modConfig");
            if (explicit != null && !explicit.trim().isEmpty()) {
                java.nio.file.Path explicitPath = java.nio.file.Paths.get(explicit.trim());
                if (java.nio.file.Files.isRegularFile(explicitPath)) return explicitPath;
            }
            java.net.URL location = AggressiveFleetBatch.class.getProtectionDomain().getCodeSource().getLocation();
            java.nio.file.Path path = java.nio.file.Paths.get(location.toURI());
            if (java.nio.file.Files.isRegularFile(path)) path = path.getParent(); // jar dir
            java.nio.file.Path[] candidates = new java.nio.file.Path[] {
                path == null ? null : path.resolve("..").resolve("config").resolve("galaxy-kernel.properties").normalize(),
                java.nio.file.Paths.get("..", "mods", "galaxy-kernel", "config", "galaxy-kernel.properties").toAbsolutePath().normalize(),
                java.nio.file.Paths.get("mods", "galaxy-kernel", "config", "galaxy-kernel.properties").toAbsolutePath().normalize()
            };
            for (java.nio.file.Path candidate : candidates) {
                if (candidate != null && java.nio.file.Files.isRegularFile(candidate)) return candidate;
            }
            return null;
        } catch (Throwable failure) { return null; }
    }

    public static void preAdvance(final BaseLocation location, final float dt) {
        if (Boolean.TRUE.equals(CROSS_DUE.get())) return;
        FrameBatch.clearGate(BatchPhase.FLEET);
        if (location == null || !enabled() || BatchDiagnostics.isTripped(BatchPhase.FLEET)) return;
        FleetScratch scratch = SCRATCH.get();
        List<CampaignFleet> jobs = scratch.jobs;
        jobs.clear();
        try {
            List<?> raw = location.getObjects() == null ? null : location.getObjects().getList(CampaignFleet.class);
            if (raw == null) return;
            for (Object item : raw) {
                CampaignFleet fleet = (CampaignFleet) item;
                if (fleet == null || fleet.isPlayerFleet()) continue;
                if (!CompatRuntime.isParallelItemAllowed("campaign.fleet", fleet, fleet.getClass().getName())) continue;
                jobs.add(fleet);
            }
        } catch (Throwable failure) { return; }
        if (!jobs.isEmpty()) FrameBatch.addWithMainRetry(FrameStage.CURRENT_LOCATION, BatchPhase.FLEET, jobs, index -> advanceFleet(jobs.get(index), dt));
    }

    /** Pre-advances all non-player fleets of all due scheduled locations in one worker batch. */
    public static void preAdvanceDue(final List<BaseLocation> locations, final float dt) {
        if (locations == null || locations.isEmpty() || !enabled() || BatchDiagnostics.isTripped(BatchPhase.FLEET)) return;
        FrameBatch.clearGate(BatchPhase.FLEET);
        FleetScratch scratch = SCRATCH.get();
        List<CampaignFleet> jobs = scratch.jobs;
        Set<CampaignFleet> seen = scratch.seen;
        jobs.clear(); seen.clear();
        for (BaseLocation location : locations) collectFleets(location, jobs, seen);
        if (jobs.isEmpty()) return;
        FrameBatch.addWithMainRetry(FrameStage.DUE_LOCATIONS, BatchPhase.FLEET, jobs, index -> advanceFleet(jobs.get(index), dt));
        CROSS_DUE.set(Boolean.TRUE);
    }

    private static void advanceFleet(final CampaignFleet fleet, final float dt) {
        if (fleet == null) return;
        Object owner = fleet.getContainingLocation();
        ParallelLocks.run(owner == null ? fleet : owner, () -> fleet.advance(dt));
    }

    private static void collectFleets(BaseLocation location, List<CampaignFleet> jobs, Set<CampaignFleet> seen) {
        try {
            List<?> raw = location == null || location.getObjects() == null ? null : location.getObjects().getList(CampaignFleet.class);
            if (raw == null) return;
            for (Object item : raw) {
                CampaignFleet fleet = (CampaignFleet) item;
                if (fleet != null && !fleet.isPlayerFleet()
                        && CompatRuntime.isParallelItemAllowed("campaign.fleet", fleet, fleet.getClass().getName())
                        && seen.add(fleet)) jobs.add(fleet);
            }
        } catch (Throwable ignored) { }
    }

    public static void finishDue() {
        CROSS_DUE.remove();
        FrameBatch.clearGate(BatchPhase.FLEET);
    }

    /** Called by the CampaignFleet.advance wrapper: skip only when pre-advanced on main. */
    public static boolean skipIfPreAdvanced(final CampaignFleet fleet) {
        return FrameBatch.skipPreAdvanced(BatchPhase.FLEET, fleet);
    }

    public static void end() {
        if (Boolean.TRUE.equals(CROSS_DUE.get())) return;
        FrameBatch.clearGate(BatchPhase.FLEET);
    }
}
