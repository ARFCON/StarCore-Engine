package perf.galaxy.test;

import com.fs.starfarer.api.campaign.econ.MarketAPI;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import perf.galaxy.schedule.MarketBatch;

/** Verifies MarketBatch scheduling math with the configured divisor. */
public final class MarketBatchBehaviorMain {
    private MarketBatchBehaviorMain() {
    }

    public static void main(String[] args) {
        check(MarketBatch.divisor() == 1, "expected marketDivisor=1");
        int divisor = MarketBatch.divisor();
        List<MarketAPI> markets = new ArrayList<MarketAPI>();
        int[] phases = new int[32];
        int[] counts = new int[32];
        for (int i = 0; i < 32; i++) {
            MarketAPI market = (MarketAPI) Proxy.newProxyInstance(
                    MarketAPI.class.getClassLoader(),
                    new Class<?>[]{MarketAPI.class},
                    (proxy, method, invocationArgs) -> null);
            markets.add(market);
            phases[i] = (System.identityHashCode(market) & Integer.MAX_VALUE) % divisor;
        }
        double total = 0.0;
        double[] lastTotals = new double[divisor];
        int[] phaseCalls = new int[divisor];
        for (int frame = 0; frame < 32; frame++) {
            float amount = 1.0f + (frame % 5);
            total += amount;
            int phase = frame % divisor;
            double expectedDelta = total - lastTotals[phase];
            lastTotals[phase] = total;
            phaseCalls[phase]++;
            List<MarketAPI> due = MarketBatch.beginFrame(markets, amount);
            List<MarketAPI> expected = new ArrayList<MarketAPI>();
            for (int i = 0; i < markets.size(); i++) {
                if (phases[i] == phase) {
                    expected.add(markets.get(i));
                }
            }
            check(due.size() == expected.size(), "due size at frame " + frame);
            for (int i = 0; i < expected.size(); i++) {
                check(due.get(i) == expected.get(i), "due order at frame " + frame);
            }
            check(Math.abs(MarketBatch.amountForFrame() - expectedDelta) < 1e-3,
                    "accumulated amount at frame " + frame);
            for (MarketAPI market : due) {
                for (int i = 0; i < markets.size(); i++) {
                    if (markets.get(i) == market) {
                        counts[i]++;
                        break;
                    }
                }
            }
        }
        for (int i = 0; i < markets.size(); i++) {
            check(counts[i] == phaseCalls[phases[i]], "update count for market " + i);
        }
        System.out.println("MARKET_BATCH_BEHAVIOR_OK");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
