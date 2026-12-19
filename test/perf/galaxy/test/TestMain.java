package perf.galaxy.test;

import perf.galaxy.parallel.CommodityBatchTest;
import perf.galaxy.config.GalaxySettingsTest;
import perf.galaxy.test.FpsDisplayPatcherTest;
import perf.galaxy.schedule.StarSystemScheduleTest;

public final class TestMain {
    private TestMain() {
    }

    public static void main(String[] args) {
        TestRunner runner = new TestRunner();
        DueQueueTest.register(runner);
        AsmTransformTest.register(runner);
        EntityIdIndexTest.register(runner);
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
