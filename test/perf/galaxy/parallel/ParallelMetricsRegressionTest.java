package perf.galaxy.parallel;

import perf.galaxy.test.TestRunner;

public final class ParallelMetricsRegressionTest {
    private ParallelMetricsRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("parallel metrics: phase totals and effective ratio", ParallelMetricsRegressionTest::summaryTotals);
    }

    private static void summaryTotals() {
        ParallelMetrics metrics = new ParallelMetrics();
        metrics.recordParallelCall("phase-a", 1000L);
        metrics.recordChunk("phase-a", 500L, 3);
        metrics.recordSerialCall("phase-b");
        String text = metrics.summary(2, PerfRuntime.topology());
        check(text.contains("calls=1"), text);
        check(text.contains("serialFallbacks=1"), text);
        check(text.contains("tasks=1"), text);
        check(text.contains("items=3"), text);
        check(text.contains("workerBusyMs=5.0E-4"), text);
        check(text.contains("wallMs=0.001"), text);
        check(text.contains("effectiveWorkerRatio=25.0"), text);
        metrics.reset();
        check(metrics.summary(2, PerfRuntime.topology()).contains("calls=0"), "reset");
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
