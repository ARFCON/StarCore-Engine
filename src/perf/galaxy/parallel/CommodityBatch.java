package perf.galaxy.parallel;

import com.fs.starfarer.api.campaign.econ.CommodityOnMarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.MutableStatWithTempMods;
import com.fs.starfarer.campaign.BaseLocation;
import com.fs.starfarer.campaign.CampaignPlanet;
import com.fs.starfarer.campaign.econ.CommodityOnMarket;
import com.fs.starfarer.campaign.econ.Market;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import perf.galaxy.stat.CompactStatMapOwner;
import perf.galaxy.stat.CompactStatModMap;

/** Advances due markets on PerfRuntime: vanilla goods at commodity granularity, modded markets one task per market. */
public final class CommodityBatch {
    private static final int MAX_CHUNK = 16;
    private static final ThreadLocal<PrepareScratch> PREPARE_SCRATCH = ThreadLocal.withInitial(PrepareScratch::new);
    private static final Map<MarketAPI, Boolean> PRECOMPUTED = java.util.Collections.synchronizedMap(new IdentityHashMap<MarketAPI, Boolean>());
    private static final Map<MarketAPI, Boolean> ENTITY_PRECOMPUTED = java.util.Collections.synchronizedMap(new IdentityHashMap<MarketAPI, Boolean>());
    private static final Map<Market, Plan> PLANS = new WeakHashMap<Market, Plan>();
    private static final ThreadLocal<Boolean> ENTITY_CROSS = new ThreadLocal<Boolean>();
    private static long directCalls;
    private static long precomputedHits;
    private static long marketCalls;
    private static long marketJobs;
    private static long sampleCounter;
    private static volatile long lastLogNanos;

    private CommodityBatch() {
    }

    private static final class Job {
        final Market market;
        final CommodityOnMarketAPI commodity;
        Job(Market market, CommodityOnMarketAPI commodity) { this.market = market; this.commodity = commodity; }
        void run(float days) {
            if (market != null) advanceListSerial(market.getCommodities(), days);
            else advanceOne(commodity, days);
        }
    }

    private static final class Plan {
        final List<?> source;
        final int size;
        final Object first;
        final List<Job> jobs;
        Plan(List<?> source, int size, Object first, List<Job> jobs) {
            this.source = source; this.size = size; this.first = first; this.jobs = jobs;
        }
    }

    public static void advanceCommodities(Market market, float days) {
        if (market == null) return;
        boolean hit = PRECOMPUTED.remove(market) != null || ENTITY_PRECOMPUTED.remove(market) != null;
        directCalls++;
        if (hit) { precomputedHits++; debugCounts(); return; }
        List<? extends CommodityOnMarketAPI> list = market.getCommodities();
        if (list == null || list.isEmpty()) return;
        // Direct path is only a fallback for markets not covered by MarketBatch; keep the
        // market's order on the calling thread. Never spawn one pool phase per market.
        advanceListSerial(list, days);
        debugCounts();
    }

    private static void debugCounts() {
        if ((sampleCounter++ & 255L) != 0L) return;
        long now = System.nanoTime();
        long last = lastLogNanos;
        if (now - last < 5_000_000_000L) return;
        synchronized (CommodityBatch.class) {
            lastLogNanos = now;
            String line = java.time.Instant.now() + " direct=" + directCalls + " hits=" + precomputedHits
                    + " markets=" + marketCalls + " jobs=" + marketJobs + System.lineSeparator();
            directCalls = 0; precomputedHits = 0; marketCalls = 0; marketJobs = 0;
            try {
                java.nio.file.Path file = java.nio.file.Paths.get(System.getProperty("com.fs.starfarer.settings.paths.logs", "."), "commodity-debug.log");
                java.nio.file.Files.write(file, line.getBytes(java.nio.charset.StandardCharsets.UTF_8), java.nio.file.StandardOpenOption.CREATE, java.nio.file.StandardOpenOption.APPEND);
            } catch (Exception ignored) { }
        }
    }

    /** Pre-advances planet condition-only markets advanced by BaseCampaignEntity.advance in this location. */
    public static void preAdvanceEntities(BaseLocation location, float days) {
        if (Boolean.TRUE.equals(ENTITY_CROSS.get()) || location == null) return;
        ENTITY_PRECOMPUTED.clear();
        List<MarketAPI> markets = new ArrayList<MarketAPI>();
        collectPlanetMarkets(java.util.Collections.singletonList(location), markets);
        if (!markets.isEmpty()) runForMarkets(markets, days, ENTITY_PRECOMPUTED);
    }

    /** Cross-location entity-market batch for all due scheduled locations. */
    public static void preAdvanceDueLocations(List<BaseLocation> locations, float days) {
        if (locations == null || locations.isEmpty()) return;
        ENTITY_PRECOMPUTED.clear();
        List<MarketAPI> markets = new ArrayList<MarketAPI>();
        collectPlanetMarkets(locations, markets);
        if (!markets.isEmpty()) runForMarkets(markets, days, ENTITY_PRECOMPUTED);
        ENTITY_CROSS.set(Boolean.TRUE);
    }

    public static void finishDueEntities() {
        ENTITY_CROSS.remove();
        ENTITY_PRECOMPUTED.clear();
    }

    private static void collectPlanetMarkets(List<BaseLocation> locations, List<MarketAPI> markets) {
        java.util.Set<MarketAPI> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<MarketAPI, Boolean>());
        for (BaseLocation location : locations) {
            try {
                List<?> planets = location == null || location.getObjects() == null ? null : location.getObjects().getList(CampaignPlanet.class);
                if (planets == null) continue;
                for (Object item : planets) {
                    MarketAPI market = ((CampaignPlanet) item).getMarket();
                    if (market != null && market.isPlanetConditionMarketOnly() && market instanceof Market && seen.add(market)) markets.add(market);
                }
            } catch (Throwable ignored) { }
        }
    }

    private static final class PrepareScratch {
        final ArrayList<MarketAPI> eligible = new ArrayList<MarketAPI>(64);
        final ArrayList<Job> jobs = new ArrayList<Job>(64);
    }

    /** Registers planned commodity jobs via a sink (FrameBatch) without allocating per-item wrappers. */
    public static List<MarketAPI> prepareMarkets(List<MarketAPI> markets, float days, CommoditySink sink) {
        PRECOMPUTED.clear();
        PrepareScratch scratch = PREPARE_SCRATCH.get();
        scratch.eligible.clear(); scratch.jobs.clear();
        List<MarketAPI> eligible = scratch.eligible;
        if (markets == null || markets.isEmpty() || sink == null) return eligible;
        marketCalls++;
        List<Job> jobs = scratch.jobs;
        collectJobs(markets, eligible, jobs);
        marketJobs += jobs.size();
        if (!jobs.isEmpty()) sink.accept(jobs, index -> jobs.get(index).run(days));
        return eligible;
    }

    public static void markPrecomputed(List<MarketAPI> eligible) {
        if (eligible == null) return;
        for (MarketAPI market : eligible) PRECOMPUTED.put(market, Boolean.TRUE);
    }

    /** Pre-advances every due Market: vanilla goods item-level, modded markets market-level, all on workers. */
    public static void advanceMarkets(List<MarketAPI> markets, float days) {
        PRECOMPUTED.clear();
        if (markets == null || markets.isEmpty()) return;
        marketCalls++;
        runForMarkets(markets, days, PRECOMPUTED);
    }

    private static void runForMarkets(List<MarketAPI> markets, float days, Map<MarketAPI, Boolean> target) {
        List<MarketAPI> eligible = new ArrayList<MarketAPI>(markets.size());
        List<Job> jobs = new ArrayList<Job>();
        collectJobs(markets, eligible, jobs);
        marketJobs += jobs.size();
        if (jobs.isEmpty()) return;
        boolean[] done = new boolean[jobs.size()];
        int chunk = Math.max(1, Math.min(MAX_CHUNK, jobs.size() / Math.max(1, PerfRuntime.workers() * 4)));
        Throwable failure = PerfRuntime.forEachCatching("commodity-market", jobs.size(), 1, chunk, index -> {
            jobs.get(index).run(days);
            done[index] = true;
        });
        if (failure != null) finishMissing(jobs, done, days);
        for (MarketAPI market : eligible) target.put(market, Boolean.TRUE);
    }

    private static void collectJobs(List<MarketAPI> markets, List<MarketAPI> eligible, List<Job> jobs) {
        for (MarketAPI api : markets) {
            if (!(api instanceof Market)) continue;
            Market market = (Market) api;
            List<? extends CommodityOnMarketAPI> list = market.getCommodities();
            if (list == null || list.isEmpty()) continue;
            eligible.add(api);
            jobs.addAll(planFor(market, list).jobs);
        }
    }

    private static Plan planFor(Market market, List<? extends CommodityOnMarketAPI> list) {
        Plan plan = PLANS.get(market);
        Object first = list.isEmpty() ? null : list.get(0);
        if (plan != null && plan.source == list && plan.size == list.size() && plan.first == first) return plan;
        List<Job> jobs = new ArrayList<Job>();
        if (market.getClass() == Market.class && allWhitelisted(list)) {
            for (CommodityOnMarketAPI commodity : list) jobs.add(new Job(null, commodity));
        } else {
            jobs.add(new Job(market, null));
        }
        plan = new Plan(list, list.size(), first, jobs);
        PLANS.put(market, plan);
        return plan;
    }

    private static void finishMissing(List<Job> jobs, boolean[] done, float days) {
        for (int i = 0; i < jobs.size(); i++) if (!done[i]) jobs.get(i).run(days);
    }

    static void advanceList(List<? extends CommodityOnMarketAPI> commodities, float days) {
        // A single market's list is kept contiguous; cross-market parallelisation happens in
        // advanceMarkets (one pooled batch per frame), avoiding per-market pool barriers.
        advanceListSerial(commodities, days);
    }

    static boolean shouldParallelize(int itemCount) {
        return itemCount > 0;
    }

    /** Fast path over the compact flat-mod map without allocating a HashMap view. */
    public static Object getEMod(MutableStatWithTempMods stat) {
        if (stat instanceof CompactStatMapOwner owner) {
            CompactStatModMap map = owner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_FLAT, false);
            return map == null || map.isEmpty() ? null : map.get("eMod");
        }
        HashMap<?, ?> mods = stat.getFlatMods();
        return mods == null || mods.isEmpty() ? null : mods.get("eMod");
    }

    /** Replaces the initial containsKey("eMod") in reapplyEventMod without a view allocation. */
    public static boolean hasEMod(MutableStatWithTempMods stat) {
        if (stat instanceof CompactStatMapOwner owner) {
            CompactStatModMap map = owner.ssoptimizer$getMapSlot(CompactStatMapOwner.SLOT_FLAT, false);
            return map != null && !map.isEmpty() && map.containsKey("eMod");
        }
        HashMap<?, ?> mods = stat.getFlatMods();
        return mods != null && mods.containsKey("eMod");
    }

    private static void advanceListSerial(List<? extends CommodityOnMarketAPI> commodities, float days) {
        if (commodities == null) return;
        for (CommodityOnMarketAPI commodity : commodities) advanceOne(commodity, days);
    }

    private static boolean allWhitelisted(List<? extends CommodityOnMarketAPI> commodities) {
        for (CommodityOnMarketAPI commodity : commodities) {
            if (commodity == null || commodity.getClass() != CommodityOnMarket.class) return false;
        }
        return true;
    }

    private static void advanceOne(CommodityOnMarketAPI commodity, float days) {
        commodity.getAvailableStat().advance(days);
        commodity.getTradeMod().advance(days);
        commodity.getTradeModPlus().advance(days);
        commodity.getTradeModMinus().advance(days);
        commodity.reapplyEventMod();
    }
}
