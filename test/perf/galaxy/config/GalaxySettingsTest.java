package perf.galaxy.config;

import perf.galaxy.test.TestRunner;

public final class GalaxySettingsTest {
    private GalaxySettingsTest() {
    }

    public static void register(TestRunner runner) {
        runner.run("single source config: defaults", GalaxySettingsTest::defaults);
    }

    private static void defaults() {
        check("all".equals(GalaxySettings.get("profile")), "profile must come from config");
        check("auto".equals(GalaxySettings.get("parallelThreads")), "parallelThreads must come from config");
        check(GalaxySettings.getInt("marketDivisor", -1) == 4, "marketDivisor must come from config");
        check(GalaxySettings.getInt("minParallelItems", -1) == 256, "minParallelItems must come from config");
        check(GalaxySettings.getInt("maxWorkers", -1) == 24, "maxWorkers must come from config");
        check(GalaxySettings.getBoolean("marketCommodityParallel", false), "marketCommodityParallel must come from config");
        check(GalaxySettings.getBoolean("batchCommodityParallel", false), "batchCommodityParallel must come from config");
        check(GalaxySettings.getBoolean("starSystemSchedule", false), "starSystemSchedule must come from config");
        check(GalaxySettings.getBoolean("marketEventCache", false), "marketEventCache must come from config");
        check(GalaxySettings.getBoolean("opaquePresent", false), "opaquePresent must default true in config");
        check(GalaxySettings.getBoolean("genirBatch", false), "genirBatch must default true in config");
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
