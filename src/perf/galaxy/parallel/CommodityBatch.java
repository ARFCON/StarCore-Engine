package perf.galaxy.parallel;

import com.fs.starfarer.api.campaign.econ.CommodityOnMarketAPI;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import com.fs.starfarer.api.combat.MutableStatWithTempMods;
import com.fs.starfarer.campaign.econ.CommodityOnMarket;
import com.fs.starfarer.campaign.econ.Market;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import perf.galaxy.config.GalaxySettings;

/** Advances a market's commodity loop; exact vanilla commodities may run on the worker pool. */
public final class CommodityBatch {
    private static final int GRANULARITY = 8;
    private static final int MIN_PARALLEL_ITEMS = GalaxySettings.getInt("minParallelItems", Integer.MAX_VALUE);
    private static final Map<MarketAPI, Boolean> PRECOMPUTED = new IdentityHashMap<MarketAPI, Boolean>();

    private CommodityBatch() {
    }

    public static void advanceCommodities(Market market, float days) {
        if (PRECOMPUTED.remove(market) != null) {
            return;
        }
        advanceList(market.getCommodities(), days);
    }

    /** Pre-advances all whitelisted due markets in one worker-pool invocation. */
    public static void advanceMarkets(List<MarketAPI> markets, float days) {
        PRECOMPUTED.clear();
        if (markets == null || markets.isEmpty()) {
            return;
        }
        List<MarketAPI> eligible = new ArrayList<MarketAPI>(markets.size());
        for (MarketAPI market : markets) {
            if (!(market instanceof Market)) {
                continue;
            }
            List<? extends CommodityOnMarketAPI> commodities = ((Market) market).getCommodities();
            if (commodities == null || commodities.isEmpty() || !allWhitelisted(commodities)) {
                continue;
            }
            eligible.add(market);
        }
        if (eligible.isEmpty()) {
            return;
        }
        GalaxyParallel.forEach(eligible.size(), 1, index -> {
            Market market = (Market) eligible.get(index);
            advanceListSerial(market.getCommodities(), days);
        });
        for (MarketAPI market : eligible) {
            PRECOMPUTED.put(market, Boolean.TRUE);
        }
    }

    static void advanceList(List<? extends CommodityOnMarketAPI> commodities, float days) {
        if (commodities == null || commodities.isEmpty()) {
            return;
        }
        if (!shouldParallelize(commodities.size()) || !allWhitelisted(commodities)) {
            advanceListSerial(commodities, days);
            return;
        }
        GalaxyParallel.forEach(commodities.size(), GRANULARITY, index -> {
            advanceOne(commodities.get(index), days);
        });
    }

    static boolean shouldParallelize(int itemCount) {
        return itemCount >= MIN_PARALLEL_ITEMS;
    }

    /** Avoids two HashMap.get calls when a commodity has no flat temporary mods. */
    public static Object getEMod(MutableStatWithTempMods stat) {
        HashMap<?, ?> mods = stat.getFlatMods();
        if (mods == null || mods.isEmpty()) {
            return null;
        }
        return mods.get("eMod");
    }


    private static void advanceListSerial(List<? extends CommodityOnMarketAPI> commodities, float days) {
        for (CommodityOnMarketAPI commodity : commodities) {
            advanceOne(commodity, days);
        }
    }

    private static boolean allWhitelisted(List<? extends CommodityOnMarketAPI> commodities) {
        for (CommodityOnMarketAPI commodity : commodities) {
            if (commodity == null || commodity.getClass() != CommodityOnMarket.class) {
                return false;
            }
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
