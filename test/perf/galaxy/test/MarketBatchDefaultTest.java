package perf.galaxy.test;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.schedule.MarketBatch;

public final class MarketBatchDefaultTest {
    private MarketBatchDefaultTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("market batch: divisor 1 passthrough", MarketBatchDefaultTest::passthrough);
    }

    private static void passthrough() {
        int divisor = MarketBatch.divisor();
        check(divisor >= 1 && divisor <= 16, "configured divisor out of range: " + divisor);
        if (divisor != 1) {
            check(MarketBatch.commodityParallelEnabled(), "all profile config should enable commodity parallel");
            return;
        }
        List<MarketAPI> markets = new ArrayList<MarketAPI>();
        for (int i = 0; i < 3; i++) {
            markets.add((MarketAPI) Proxy.newProxyInstance(
                    MarketAPI.class.getClassLoader(),
                    new Class<?>[]{MarketAPI.class},
                    (proxy, method, invocationArgs) -> null));
        }
        float amount = 0.25f;
        List<MarketAPI> out = MarketBatch.beginFrame(markets, amount);
        check(out != markets && out.size() == markets.size(), "divisor=1 must return a copied list");
        for (int i = 0; i < markets.size(); i++) {
            check(out.get(i) == markets.get(i), "divisor=1 copy order changed");
        }
        check(MarketBatch.amountForFrame() == amount, "divisor=1 must keep the frame amount");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
