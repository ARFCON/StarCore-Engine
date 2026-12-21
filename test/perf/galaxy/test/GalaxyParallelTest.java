package perf.galaxy.test;

import perf.galaxy.parallel.CpuTopology;
import perf.galaxy.fleet.FleetCacheMetrics;
import perf.galaxy.parallel.PerfRuntime;
import perf.galaxy.parallel.GalaxyParallel;

public final class GalaxyParallelTest {
    private GalaxyParallelTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("parallel: automatic worker policy", GalaxyParallelTest::workerPolicy);
        runner.run("parallel: topology parser", GalaxyParallelTest::topologyParser);
        runner.run("parallel: range results match serial", GalaxyParallelTest::rangeResults);
        runner.run("parallel: empty and small work stays safe", GalaxyParallelTest::smallWork);
        runner.run("parallel: metrics are emitted", GalaxyParallelTest::metricsSummary);
        runner.run("parallel: small market batches split", GalaxyParallelTest::smallBatchSplit);
        runner.run("parallel: explicit chunk and catching loop", GalaxyParallelTest::explicitChunkAndCatching);
    }

    private static void workerPolicy() {
        check(GalaxyParallel.autoWorkers(20) == 19, "20 logical should leave one core reserved");
        check(GalaxyParallel.autoWorkers(12) == 11, "12 logical should use 11 workers");
        check(GalaxyParallel.autoWorkers(8) == 7, "8 logical should use 7 workers");
        check(GalaxyParallel.autoWorkers(4) == 3, "4 logical should use 3 workers");
        check(GalaxyParallel.autoWorkers(3) == 2, "3 logical should use 2 workers");
        check(GalaxyParallel.autoWorkers(1) == 1, "1 logical should use 1 worker");
        check(GalaxyParallel.autoWorkers(64) == 24, "64 logical should cap at configured maxWorkers");
        check(GalaxyParallel.workers() >= 1 && GalaxyParallel.workers() <= 24, "worker count out of range");
    }

    private static void topologyParser() {
        CpuTopology amd = CpuTopology.parse("logical=12,physical=6,p=6,e=0,amd=true");
        check(amd.logical() == 12 && amd.physical() == 6 && amd.performance() == 6 && amd.efficiency() == 0, "AMD topology parse failed");
        check(amd.isAmd() && amd.hasSmt(), "AMD topology flags failed");
        CpuTopology intel = CpuTopology.parse("logical=20;physical=14;p=6;e=8;amd=false");
        check(intel.logical() == 20 && intel.performance() == 6 && intel.efficiency() == 8 && !intel.isAmd(), "Intel topology parse failed");
        CpuTopology malformed = CpuTopology.parse("logical=x,physical=-3,p=abc");
        check(malformed.logical() >= 1 && malformed.physical() >= 1, "malformed topology fallback failed");
    }

    private static void rangeResults() {
        int count = 1000;
        int[] output = new int[count];
        GalaxyParallel.forEach(count, 2, index -> output[index] = index * 3 + 1);
        for (int index = 0; index < count; index++) {
            check(output[index] == index * 3 + 1, "parallel range mismatch at " + index);
        }
    }

    private static void smallWork() {
        int[] output = new int[3];
        GalaxyParallel.forEach(0, 2, index -> output[index] = 1);
        GalaxyParallel.forEach(1, 2, index -> output[0] = 7);
        GalaxyParallel.forEach(3, 100, index -> output[index] = index + 10);
        check(output[0] == 10 && output[1] == 11 && output[2] == 12, "small range fallback failed");
    }

    private static void metricsSummary() {
        GalaxyParallel.resetMetrics();
        int[] output = new int[4096];
        GalaxyParallel.forEach(output.length, 2, index -> output[index] = index);
        check(output[4095] == 4095, "large parallel range failed");
        String summary = GalaxyParallel.metricsSummary();
        check(summary.contains("workers=") && summary.contains("effectiveWorkerRatio="), "metrics summary missing fields: " + summary);
        check(summary.contains("calls=1"), "metrics call count missing: " + summary);
        GalaxyParallel.resetMetrics();
        GalaxyParallel.forEach("phase-test", 256, 2, index -> output[index] = index);
        check(GalaxyParallel.metricsSummary().contains("phase-test"), "phase metrics missing");
        FleetCacheMetrics.reset();
        check(FleetCacheMetrics.summary().contains("countsCalls=") && FleetCacheMetrics.summary().contains("strengthOtherCalls="), "fleet cache metrics summary missing");
    }

    private static void smallBatchSplit() {
        check(PerfRuntime.chunkSize(37, 18) == 1, "37 markets on 18 workers should split into single-item chunks");
        check(PerfRuntime.chunkSize(1000, 18) <= 256, "large chunk must stay bounded");
    }

    private static void explicitChunkAndCatching() {
        int[] output = new int[64];
        GalaxyParallelTestSupport.runWithChunk(output);
        check(output[63] == 63, "explicit chunk loop failed");
        Throwable failure = GalaxyParallelTestSupport.runCatchingFailure();
        check(failure != null && "expected".equals(failure.getMessage()), "catching loop did not return first failure");
        check(!PerfRuntime.isWorkerThread(), "test thread should not be a worker thread");
    }

    private static final class GalaxyParallelTestSupport {
        static void runWithChunk(int[] output) {
            PerfRuntime.forEach(output.length, 2, 2, index -> output[index] = index);
        }
        static Throwable runCatchingFailure() {
            return PerfRuntime.forEachCatching(64, 2, 2, index -> { if (index == 17) throw new AssertionError("expected"); });
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
