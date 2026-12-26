package perf.galaxy.campaign;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.campaign.BaseLocation;
import com.fs.starfarer.campaign.CampaignPlanet;
import com.fs.starfarer.campaign.econ.Market;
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
import perf.galaxy.agent.FeatureSwitches;
import perf.galaxy.compat.CompatRuntime;
import perf.galaxy.config.GalaxySettings;
import perf.galaxy.parallel.CommodityBatch;
import perf.galaxy.parallel.MarketBatchRegistry;
import perf.galaxy.parallel.PerfRuntime;

/** Aggressive full-market parallel batch: conditions/industries/plugins and goods leave main when enabled. */
public final class AggressiveMarketBatch {
    private static final ThreadLocal<Set<Market>> ECONOMY = new ThreadLocal<Set<Market>>();
    private static final ThreadLocal<Set<Market>> ENTITY = new ThreadLocal<Set<Market>>();
    private static final ThreadLocal<MarketScratch> SCRATCH = ThreadLocal.withInitial(MarketScratch::new);

    private static final class MarketScratch {
        final ArrayList<Market> jobs = new ArrayList<Market>(64);
        final ArrayList<MarketAPI> precompute = new ArrayList<MarketAPI>(64);
        final Set<Market> seen = Collections.newSetFromMap(new IdentityHashMap<Market, Boolean>());
    }
    private static final ThreadLocal<Boolean> RUNNING = new ThreadLocal<Boolean>();
    private static final ThreadLocal<Boolean> CROSS = new ThreadLocal<Boolean>();
    private static final ThreadLocal<Boolean> FULL_ENTITY = new ThreadLocal<Boolean>();
    private static volatile boolean cachedEnabled;
    private static volatile long cachedAt;

    private AggressiveMarketBatch() { }

    public static boolean enabled() {
        if (!AggressiveFleetBatch.enabled() || CompatRuntime.isMarketParallelYielded()) {
            cachedEnabled = false;
            cachedAt = System.currentTimeMillis();
            return false;
        }
        String override = System.getProperty("starsector.galaxy.aggressiveMarketParallel");
        if (override != null) {
            cachedEnabled = Boolean.parseBoolean(override.trim());
            cachedAt = System.currentTimeMillis();
            return cachedEnabled;
        }
        long now = System.currentTimeMillis();
        if (now - cachedAt < 1000L) return cachedEnabled;
        cachedAt = now;
        cachedEnabled = FeatureSwitches.marketSkipGate()
                && GalaxySettings.getBoolean("aggressiveMarketParallel", true);
        return cachedEnabled;
    }

    private static boolean mergePhases() {
        boolean value = GalaxySettings.getBoolean("mergeMarketPhases", true);
        String override = System.getProperty("starsector.galaxy.mergeMarketPhases");
        return override == null ? value : Boolean.parseBoolean(override.trim());
    }

    public static boolean skipIfPreAdvanced(Market market) {
        if (market == null) return false;
        if (FrameBatch.skipPreAdvanced(BatchPhase.MARKET, market)) return true;
        if (Boolean.TRUE.equals(RUNNING.get())) return false;
        Set<Market> entity = ENTITY.get();
        return entity != null && entity.remove(market);
    }

    public static void preAdvanceDue(List<MarketAPI> due, float days) {
        FrameBatch.clearGate(BatchPhase.MARKET);
        if (due == null || due.isEmpty() || !enabled() || BatchDiagnostics.isTripped(BatchPhase.MARKET)) return;
        boolean merge = mergePhases();
        MarketScratch scratch = SCRATCH.get();
        scratch.jobs.clear(); scratch.precompute.clear(); scratch.seen.clear();
        List<Market> jobs = scratch.jobs;
        List<MarketAPI> precompute = merge ? scratch.precompute : null;
        Set<Market> seen = scratch.seen;
        List<MarketAPI> allowedDue = new ArrayList<MarketAPI>(due.size());
        for (MarketAPI api : due) {
            if (api == null) continue;
            if (!CompatRuntime.isParallelItemAllowed("campaign.market", api, api.getClass().getName())) continue;
            allowedDue.add(api);
            if (MarketBatchRegistry.isFullMarket(api.getClass()) && !api.isPlanetConditionMarketOnly()) {
                Market market = (Market) api; if (seen.add(market)) jobs.add(market);
            } else if (precompute != null) {
                precompute.add(api);
            }
        }
        if (merge) {
            List<MarketAPI> eligible = CommodityBatch.prepareMarkets(precompute, days, (items, action) ->
                    FrameBatch.addWithMainRetry(FrameStage.ECONOMY, BatchPhase.COMMODITY, items, action));
            if (!jobs.isEmpty()) registerFullMarkets(jobs, days);
            FrameBatch.commitEconomy();
            CommodityBatch.markPrecomputed(eligible);
        } else {
            List<MarketAPI> eligible = CommodityBatch.prepareMarkets(allowedDue, days, (items, action) ->
                    FrameBatch.addWithMainRetry(FrameStage.ECONOMY, BatchPhase.COMMODITY, items, action));
            FrameBatch.commitEconomy();
            CommodityBatch.markPrecomputed(eligible);
            if (!jobs.isEmpty()) {
                registerFullMarkets(jobs, days);
                FrameBatch.commitEconomy();
            }
        }
    }

    private static void registerFullMarkets(List<Market> jobs, float days) {
        FrameBatch.add(FrameStage.ECONOMY, BatchPhase.MARKET, jobs, index -> advanceMarket(jobs.get(index), days));
    }

    private static void advanceMarket(final Market market, final float days) {
        if (market == null) return;
        Object owner = market.getContainingLocation();
        ParallelLocks.run(owner == null ? market : owner, () -> market.advance(days));
    }

    public static void preAdvanceEntities(BaseLocation location, float days) {
        if (Boolean.TRUE.equals(CROSS.get()) || location == null || !enabled() || BatchDiagnostics.isTripped(BatchPhase.MARKET)) return;
        CommodityBatch.preAdvanceEntities(location, days);
        ENTITY.remove();
        List<Market> jobs = collectPlanets(Collections.singletonList(location));
        if (!jobs.isEmpty()) run(jobs, days, ENTITY);
    }

    public static void preAdvanceDueLocations(List<BaseLocation> locations, float days) {
        if (locations == null || locations.isEmpty() || !enabled() || BatchDiagnostics.isTripped(BatchPhase.MARKET)) return;
        CommodityBatch.preAdvanceDueLocations(locations, days);
        ENTITY.remove();
        List<Market> jobs = collectPlanets(locations);
        if (!jobs.isEmpty()) run(jobs, days, ENTITY);
        CROSS.set(Boolean.TRUE);
    }

    public static void finishEntities() {
        if (Boolean.TRUE.equals(CROSS.get())) return;
        ENTITY.remove();
        CommodityBatch.finishDueEntities();
    }

    public static void finishDueLocations() {
        CROSS.remove();
        ENTITY.remove();
        CommodityBatch.finishDueEntities();
    }

    public static void preAdvanceDueLocationsAuto(List<BaseLocation> locations, float days) {
        if (AggressiveEntityBatch.enabled()) return;
        boolean full = enabled();
        FULL_ENTITY.set(full);
        if (full) preAdvanceDueLocations(locations, days);
        else CommodityBatch.preAdvanceDueLocations(locations, days);
    }

    public static void finishDueAuto() {
        if (AggressiveEntityBatch.enabled()) return;
        Boolean full = FULL_ENTITY.get();
        FULL_ENTITY.remove();
        if (Boolean.TRUE.equals(full)) finishDueLocations();
        else CommodityBatch.finishDueEntities();
    }

    public static void preAdvanceEntitiesAuto(BaseLocation location, float days) {
        if (AggressiveEntityBatch.enabled()) return;
        if (enabled()) preAdvanceEntities(location, days);
        else CommodityBatch.preAdvanceEntities(location, days);
    }

    public static void finishEntitiesAuto() {
        if (AggressiveEntityBatch.enabled()) return;
        if (enabled()) finishEntities();
        else CommodityBatch.finishDueEntities();
    }

    private static List<Market> collectPlanets(List<BaseLocation> locations) {
        List<Market> jobs = new ArrayList<Market>();
        Set<Market> seen = Collections.newSetFromMap(new IdentityHashMap<Market, Boolean>());
        for (BaseLocation location : locations) {
            try {
                List<?> planets = location == null || location.getObjects() == null ? null : location.getObjects().getList(CampaignPlanet.class);
                if (planets == null) continue;
                for (Object item : planets) {
                    MarketAPI api = ((CampaignPlanet) item).getMarket();
                    if (MarketBatchRegistry.isFullMarket(api.getClass()) && api.isPlanetConditionMarketOnly()) {
                        Market market = (Market) api;
                        if (CompatRuntime.isParallelItemAllowed("campaign.market", market, market.getClass().getName())
                                && seen.add(market)) jobs.add(market);
                    }
                }
            } catch (Throwable ignored) { }
        }
        return jobs;
    }

    private static void run(List<Market> jobs, float days, ThreadLocal<Set<Market>> target) {
        Set<Market> set = Collections.newSetFromMap(new IdentityHashMap<Market, Boolean>());
        set.addAll(jobs);
        boolean[] done = new boolean[jobs.size()];
        int chunk = Math.max(1, Math.min(8, jobs.size() / Math.max(1, PerfRuntime.workers() * 2)));
        RUNNING.set(Boolean.TRUE);
        Throwable failure = null;
        try {
            failure = PerfRuntime.forEachCatching("aggressive-market", jobs.size(), 1, chunk, index -> {
                advanceMarket(jobs.get(index), days);
                done[index] = true;
            });
        } catch (Throwable thrown) { failure = thrown; }
        finally { RUNNING.remove(); }
        if (failure != null) {
            BatchDiagnostics.trip("aggressive-market", BatchPhase.MARKET, failure);
            for (int i = 0; i < jobs.size(); i++) {
                if (done[i]) continue;
                try {
                    advanceMarket(jobs.get(i), days);
                    done[i] = true;
                } catch (Throwable retryFailure) {
                    BatchDiagnostics.trip("aggressive-market-main", BatchPhase.MARKET, retryFailure);
                }
            }
        }
        // Keep all jobs in the skip set for this frame: a failed item must not fall through
        // to the vanilla main loop and crash the game; it is retried on the next frame.
        target.set(set);
    }
}
