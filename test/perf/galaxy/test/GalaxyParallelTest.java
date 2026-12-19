package perf.galaxy.test;

import perf.galaxy.parallel.GalaxyParallel;

public final class GalaxyParallelTest {
    private GalaxyParallelTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("parallel: automatic worker policy", GalaxyParallelTest::workerPolicy);
        runner.run("parallel: range results match serial", GalaxyParallelTest::rangeResults);
        runner.run("parallel: empty and small work stays safe", GalaxyParallelTest::smallWork);
    }

    private static void workerPolicy() {
        check(GalaxyParallel.autoWorkers(20) == 12, "20 logical should use 60 percent, 12 workers");
        check(GalaxyParallel.autoWorkers(8) == 5, "8 logical should use 5 workers");
        check(GalaxyParallel.autoWorkers(4) == 2, "4 logical should use 2 workers");
        check(GalaxyParallel.autoWorkers(3) == 1, "3 logical should use 1 worker");
        check(GalaxyParallel.autoWorkers(1) == 1, "1 logical should use 1 worker");
        check(GalaxyParallel.autoWorkers(64) == 24, "64 logical should cap at configured maxWorkers");
        check(GalaxyParallel.workers() >= 1 && GalaxyParallel.workers() <= 24, "worker count out of range");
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

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
