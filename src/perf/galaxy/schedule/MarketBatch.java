package perf.galaxy.schedule;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.config.GalaxySettings;
import perf.galaxy.parallel.CommodityBatch;
import perf.galaxy.campaign.AggressiveMarketBatch;

/**
 * Optional staggered market update batching for Economy.advance.
 * Divisor 1 reproduces the original behavior. N>1 updates each market every N frames
 * with the accumulated wall-clock amount, keeping per-market simulated time continuous.
 */
public final class MarketBatch {
    private static final int DIVISOR = readDivisor();
    private static int frame;
    private static double totalAmount;
    private static double[] lastTotals;
    private static float currentAmount;
    private static final ThreadLocal<java.util.ArrayList<MarketAPI>> DUE_POOL = ThreadLocal.withInitial(() -> new java.util.ArrayList<MarketAPI>(64));

    private MarketBatch() {
    }

    public static List<MarketAPI> beginFrame(List<MarketAPI> markets, float amount) {
        List<MarketAPI> due = selectDue(markets, amount);
        if (AggressiveMarketBatch.enabled()) {
            AggressiveMarketBatch.preAdvanceDue(due, currentAmount);
        } else if (batchCommodityParallelEnabled()) {
            CommodityBatch.advanceMarkets(due, currentAmount);
        }
        return due;
    }

    private static List<MarketAPI> selectDue(List<MarketAPI> markets, float amount) {
        if (DIVISOR <= 1) {
            frame++;
            currentAmount = amount;
            return markets;
        }
        if (lastTotals == null || lastTotals.length != DIVISOR) {
            lastTotals = new double[DIVISOR];
        }
        int phase = frame % DIVISOR;
        totalAmount += amount;
        currentAmount = (float) (totalAmount - lastTotals[phase]);
        lastTotals[phase] = totalAmount;
        frame++;
        List<MarketAPI> due = DUE_POOL.get();
        due.clear();
        for (int i = 0; i < markets.size(); i++) {
            MarketAPI market = markets.get(i);
            if (market == null) {
                continue;
            }
            int marketPhase = (System.identityHashCode(market) & Integer.MAX_VALUE) % DIVISOR;
            if (marketPhase == phase) {
                due.add(market);
            }
        }
        return due;
    }

    public static float amountForFrame() {
        return currentAmount;
    }

    public static int divisor() {
        return DIVISOR;
    }

    private static int readDivisor() {
        int configured = GalaxySettings.getInt("marketDivisor", 1);
        if (configured < 1) {
            return 1;
        }
        return Math.min(configured, 16);
    }

    public static boolean commodityParallelEnabled() {
        return GalaxySettings.getBoolean("marketCommodityParallel", false);
    }

    public static boolean batchCommodityParallelEnabled() {
        return commodityParallelEnabled()
                && GalaxySettings.getBoolean("batchCommodityParallel", false);
    }
}
