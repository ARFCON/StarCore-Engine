package perf.galaxy.batch;

import perf.galaxy.parallel.PerfRuntime;
import perf.galaxy.test.TestRunner;

public final class BatchMetricsRegressionTest {
    private BatchMetricsRegressionTest() { }

    public static void register(final TestRunner runner) {
        runner.run("batch metrics: folded totals and shared barrier wall", BatchMetricsRegressionTest::foldedTotals);
    }

    private static void foldedTotals() {
        BatchMetrics.reset();
        BatchMetrics.recordBatchWall(1000L);
        BatchMetrics.recordPhaseParallel(BatchPhase.PEOPLE, 1000L);
        BatchMetrics.recordPhaseParallel(BatchPhase.FACTION, 1000L);
        BatchMetrics.recordBusy(BatchPhase.PEOPLE, 500L);
        BatchMetrics.recordTask(BatchPhase.PEOPLE, 3);
        BatchMetrics.recordSerial(BatchPhase.FACTION);
        String text = BatchMetrics.format(2, PerfRuntime.topology());
        check(text.contains("calls=1"), text);
        check(text.contains("serialFallbacks=1"), text);
        check(text.contains("tasks=1"), text);
        check(text.contains("items=3"), text);
        check(text.contains("workerBusyMs=5.0E-4"), text);
        check(text.contains("wallMs=0.001"), text);
        check(text.contains("effectiveWorkerRatio=25.0"), text);
        check(text.contains("aggressive-people:calls=1"), text);
        check(text.contains("aggressive-faction:calls=1"), text);
        BatchMetrics.reset();
        check(BatchMetrics.format(2, PerfRuntime.topology()).contains("calls=0"), "reset");
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
