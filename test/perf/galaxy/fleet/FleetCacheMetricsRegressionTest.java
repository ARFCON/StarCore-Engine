package perf.galaxy.fleet;

import perf.galaxy.test.TestRunner;

public final class FleetCacheMetricsRegressionTest {
    private FleetCacheMetricsRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("fleet cache metrics: summary and reset", FleetCacheMetricsRegressionTest::summaryReset);
    }

    private static void summaryReset() {
        String old = System.getProperty("starsector.galaxy.fleetCacheMetrics");
        System.setProperty("starsector.galaxy.fleetCacheMetrics", "true");
        try {
            FleetCacheMetrics.reset();
            FleetCacheMetrics.countsCall(true);
            FleetCacheMetrics.countsCall(false);
            FleetCacheMetrics.ownStrengthCall(true);
            FleetCacheMetrics.otherStrengthCall(false);
            FleetCacheMetrics.countsCompleted();
            FleetCacheMetrics.countsInvalidated();
            FleetCacheMetrics.strengthInvalidated();
            String text = FleetCacheMetrics.summary();
            check(text.contains("countsCalls=2"), text);
            check(text.contains("countsHits=1"), text);
            check(text.contains("countsMisses=1"), text);
            check(text.contains("countsCompleted=1"), text);
            check(text.contains("countsInvalidations=1"), text);
            check(text.contains("strengthOwnCalls=1"), text);
            check(text.contains("strengthOwnHits=1"), text);
            check(text.contains("strengthOtherCalls=1"), text);
            check(text.contains("strengthInvalidations=1"), text);
            FleetCacheMetrics.reset();
            check(FleetCacheMetrics.summary().contains("countsCalls=0"), "reset");
        } finally {
            if (old == null) System.clearProperty("starsector.galaxy.fleetCacheMetrics");
            else System.setProperty("starsector.galaxy.fleetCacheMetrics", old);
        }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
