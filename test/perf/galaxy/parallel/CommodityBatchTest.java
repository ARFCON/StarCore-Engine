package perf.galaxy.parallel;

import com.fs.starfarer.api.campaign.econ.CommodityOnMarketAPI;
import com.fs.starfarer.api.combat.MutableStatWithTempMods;
import com.fs.starfarer.api.campaign.econ.MarketAPI;
import java.lang.reflect.Proxy;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import perf.galaxy.test.TestRunner;

public final class CommodityBatchTest {
    private CommodityBatchTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("commodity batch: serial fallback", CommodityBatchTest::serialFallback);
        runner.run("commodity batch: aggressive parallel threshold", CommodityBatchTest::parallelThreshold);
        runner.run("commodity batch: empty market batch", CommodityBatchTest::emptyMarketBatch);
    }

    private static void parallelThreshold() {
        check(!CommodityBatch.shouldParallelize(16), "16-item markets should stay serial");
        check(CommodityBatch.shouldParallelize(32), "32-item markets should be parallel-eligible");
        check(CommodityBatch.shouldParallelize(100), "100-item markets should be parallel-eligible");
        check(CommodityBatch.shouldParallelize(128), "128-item markets should be parallel-eligible");
        check(CommodityBatch.shouldParallelize(256), "256-item markets should be parallel-eligible");
        check(CommodityBatch.shouldParallelize(512), "512-item markets should be parallel-eligible");
    }

    private static void emptyMarketBatch() {
        MarketAPI empty = (MarketAPI) Proxy.newProxyInstance(
                CommodityBatchTest.class.getClassLoader(),
                new Class<?>[]{MarketAPI.class},
                (proxy, method, args) -> null);
        List<MarketAPI> markets = Arrays.asList(null, empty);
        CommodityBatch.advanceMarkets(markets, 0.5f);
        CommodityBatch.advanceMarkets(Collections.<MarketAPI>emptyList(), 0.5f);
        CommodityBatch.advanceMarkets(null, 0.5f);
    }

    private static void serialFallback() {
        CountingStat available = new CountingStat();
        CountingStat trade = new CountingStat();
        CountingStat plus = new CountingStat();
        CountingStat minus = new CountingStat();
        int[] reapplied = {0};
        CommodityOnMarketAPI commodity = (CommodityOnMarketAPI) Proxy.newProxyInstance(
                CommodityBatchTest.class.getClassLoader(),
                new Class<?>[] {CommodityOnMarketAPI.class},
                (proxy, method, args) -> {
                    switch (method.getName()) {
                        case "getAvailableStat": return available;
                        case "getTradeMod": return trade;
                        case "getTradeModPlus": return plus;
                        case "getTradeModMinus": return minus;
                        case "reapplyEventMod": reapplied[0]++; return null;
                        default: return defaultValue(method.getReturnType());
                    }
                });
        CommodityBatch.advanceList(Collections.singletonList(commodity), 0.5f);
        check(available.calls == 1 && trade.calls == 1 && plus.calls == 1 && minus.calls == 1,
                "expected four stat advances");
        check(reapplied[0] == 1, "expected one event-mod reapply");
    }

    private static Object defaultValue(Class<?> type) {
        if (!type.isPrimitive()) {
            return null;
        }
        if (type == boolean.class) {
            return false;
        }
        if (type == char.class) {
            return (char) 0;
        }
        if (type == float.class) {
            return 0.0f;
        }
        if (type == double.class) {
            return 0.0d;
        }
        if (type == long.class) {
            return 0L;
        }
        return 0;
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }

    private static final class CountingStat extends MutableStatWithTempMods {
        private int calls;

        CountingStat() {
            super(0.0f);
        }

        @Override
        public void advance(float days) {
            calls++;
            super.advance(days);
        }
    }
}
