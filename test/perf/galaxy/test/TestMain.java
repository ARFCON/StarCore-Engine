package perf.galaxy.test;

import perf.galaxy.parallel.CommodityBatchTest;
import perf.galaxy.index.LocationEntityMapTest;
import perf.galaxy.campaign.FleetViewBatchRegressionTest;
import perf.galaxy.fleet.FleetCacheMetricsRegressionTest;
import perf.galaxy.campaign.StringCaseCacheTest;
import perf.galaxy.parallel.ParallelMetricsRegressionTest;
import perf.galaxy.render.GenirBatchRegressionTest;
import perf.galaxy.render.GenirCommandBatcherRegressionTest;
import perf.galaxy.render.ContrailScratchRegressionTest;
import perf.galaxy.parallel.PerfRuntimeNestedTest;
import perf.galaxy.batch.BatchReuseTest;
import perf.galaxy.batch.BatchMetricsRegressionTest;
import perf.galaxy.config.GalaxySettingsTest;
import perf.galaxy.test.FpsDisplayPatcherTest;
import perf.galaxy.schedule.StarSystemScheduleTest;

public final class TestMain {
    private TestMain() {
    }

    public static void main(String[] args) {
        TestRunner runner = new TestRunner();
        BatchReuseTest.register(runner);
        FleetViewBatchRegressionTest.register(runner);
        FleetCacheMetricsRegressionTest.register(runner);
        StringCaseCacheTest.register(runner);
        BatchMetricsRegressionTest.register(runner);
        ParallelMetricsRegressionTest.register(runner);
        GenirBatchRegressionTest.register(runner);
        GenirCommandBatcherRegressionTest.register(runner);
        ContrailScratchRegressionTest.register(runner);
        PerfRuntimeNestedTest.register(runner);
        DueQueueTest.register(runner);
        AsmTransformTest.register(runner);
        EntityIdIndexTest.register(runner);
        LocationEntityMapTest.register(runner);
        LocationIndexPatcherTest.register(runner);
        StarSystemIndexTest.register(runner);
        StarSystemIndexPatcherTest.register(runner);
        ShadowLogTest.register(runner);
        CommodityOnMarketPatcherTest.register(runner);
        MarketSchedulePatcherTest.register(runner);
        MarketBatchDefaultTest.register(runner);
        CampaignEntityIdMapTest.register(runner);
        GalaxyParallelTest.register(runner);
        CommodityBatchTest.register(runner);
        GalaxySettingsTest.register(runner);
        FpsDisplayPatcherTest.register(runner);
        MarketCommodityPatcherTest.register(runner);
        StarSystemSchedulePatcherTest.register(runner);
        StarSystemScheduleTest.register(runner);
        CommodityDirtyPatcherTest.register(runner);
        BaseLocationBridgePatcherTest.register(runner);
        CollisionGridBvhTest.register(runner);
        CollisionGridBvhBuildTest.register(runner);
        CombatNaNGuardTest.register(runner);
        FastMathTest.register(runner);
        MiscNormalizeAnglePatcherTest.register(runner);
        StatMutationPatcherTest.register(runner);
        FleetMembershipVersionPatcherTest.register(runner);
        FleetCacheTransformerTest.register(runner);
        FleetFrameClockTransformerTest.register(runner);
        FleetCallSiteTransformerTest.register(runner);
        ObjectRepositoryBatchTransformerTest.register(runner);
        LayeredRendererTransformerTest.register(runner);
        CombatEngineMembershipTransformerTest.register(runner);
        IndexRegistryTest.register(runner);
        FastXmlReaderTest.register(runner);
        FastXmlWriterTest.register(runner);
        FastContainsArrayListTest.register(runner);
        WeakKeyMapTest.register(runner);
        StatIndexTest.register(runner);
        CompactStatMapTest.register(runner);
        CompactStatMapTransformerTest.register(runner);
        if (runner.finish() != 0) {
            System.exit(1);
        }
    }
}
