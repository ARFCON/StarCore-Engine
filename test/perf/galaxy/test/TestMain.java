package perf.galaxy.test;

import io.combatturbo.agent.Ct095GuardTest;
import io.combatturbo.agent.FrTessGuardTest;
import perf.galaxy.assets.AssetsTest;
import io.combatturbo.agent.ai.CtParallelCompatTest;
import perf.galaxy.parallel.CommodityBatchTest;
import perf.galaxy.index.LocationEntityMapTest;
import perf.galaxy.campaign.FleetViewBatchRegressionTest;
import perf.galaxy.fleet.FleetCacheMetricsRegressionTest;
import perf.galaxy.fleet.FleetCacheFailOpenTest;
import perf.galaxy.fleet.FleetHullCacheFailOpenTest;
import perf.galaxy.fleet.FleetSaveCrewGuardTest;
import perf.galaxy.campaign.StringCaseCacheTest;
import perf.galaxy.parallel.ParallelMetricsRegressionTest;
import perf.galaxy.render.GenirBatchRegressionTest;
import perf.galaxy.render.GenirCommandBatcherRegressionTest;
import perf.galaxy.render.ContrailScratchRegressionTest;
import perf.galaxy.render.MociRenderGuardRegressionTest;
import perf.galaxy.render.RenderFabricRegressionTest;
import perf.galaxy.parallel.PerfRuntimeNestedTest;
import perf.galaxy.batch.BatchReuseTest;
import perf.galaxy.batch.BatchMetricsRegressionTest;
import perf.galaxy.config.GalaxySettingsTest;
import perf.galaxy.config.FrfixCsvTest;
import perf.galaxy.test.FpsDisplayPatcherTest;
import perf.galaxy.schedule.StarSystemScheduleTest;
import perf.galaxy.compat.CompatCoreTest;
import perf.galaxy.compat.CompatFaultTest;
import perf.galaxy.compat.CompatIntegrationTest;
import perf.galaxy.compat.CompatBatchLimitsTest;
import perf.galaxy.compat.CompatBatchPolicyTest;
import perf.galaxy.compat.CompatRenderIntegrationTest;
import perf.galaxy.campaign.CompatParallelPolicyTest;
import perf.galaxy.agent.SoundStoreGuardTransformerTest;
import perf.galaxy.agent.SoundStoreGuardRegistrationTest;
import perf.galaxy.agent.MusicSpecGuardTransformerTest;
import perf.galaxy.agent.W4SwitchSplitTest;
import perf.galaxy.batch.W4BatchDefectTest;
import perf.galaxy.campaign.W4FrameBatchCampaignTest;
import perf.galaxy.campaign.EntityParallelPolicyTest;
import perf.galaxy.index.TagIndexConcurrencyTest;
import perf.galaxy.combat.LayeredRendererConcurrencyTest;
import perf.galaxy.render.BattleRenderGuidanceTest;
import perf.galaxy.mod.BattleModeFlowTest;

public final class TestMain {
    private TestMain() {
    }

    public static void main(String[] args) {
        if (System.getProperty("starsector.galaxy.frPresent") == null) {
            System.setProperty("starsector.galaxy.frPresent", "false");
        }
        TestRunner runner = new TestRunner();
        BatchReuseTest.register(runner);
        W4BatchDefectTest.register(runner);
        W4FrameBatchCampaignTest.register(runner);
        EntityParallelPolicyTest.register(runner);
        perf.galaxy.campaign.ParallelSafetyTest.register(runner);
        TagIndexConcurrencyTest.register(runner);
        LayeredRendererConcurrencyTest.register(runner);
        FleetViewBatchRegressionTest.register(runner);
        FleetCacheMetricsRegressionTest.register(runner);
        FleetCacheFailOpenTest.register(runner);
        FleetHullCacheFailOpenTest.register(runner);
        FleetSaveCrewGuardTest.register(runner);
        StringCaseCacheTest.register(runner);
        BatchMetricsRegressionTest.register(runner);
        ParallelMetricsRegressionTest.register(runner);
        GenirBatchRegressionTest.register(runner);
        GenirCommandBatcherRegressionTest.register(runner);
        ContrailScratchRegressionTest.register(runner);
        MociRenderGuardRegressionTest.register(runner);
        RenderFabricRegressionTest.register(runner);
        AssetsTest.register(runner);
        PerfRuntimeNestedTest.register(runner);
        AsmTransformTest.register(runner);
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
        FrfixCsvTest.register(runner);
        FpsDisplayPatcherTest.register(runner);
        MarketCommodityPatcherTest.register(runner);
        StarSystemSchedulePatcherTest.register(runner);
        StarSystemScheduleTest.register(runner);
        CommodityDirtyPatcherTest.register(runner);
        BaseLocationBridgePatcherTest.register(runner);
        CollisionGridBvhTest.register(runner);
        CollisionGridBvhBuildTest.register(runner);
        CombatNaNGuardTest.register(runner);
        MiscNormalizeAnglePatcherTest.register(runner);
        StatMutationPatcherTest.register(runner);
        FleetMembershipVersionPatcherTest.register(runner);
        FleetCacheTransformerTest.register(runner);
        FleetFrameClockTransformerTest.register(runner);
        FleetCallSiteTransformerTest.register(runner);
        ObjectRepositoryBatchTransformerTest.register(runner);
        LayeredRendererTransformerTest.register(runner);
        CombatEngineMembershipTransformerTest.register(runner);
        FastXmlReaderTest.register(runner);
        FastXmlWriterTest.register(runner);
        FastContainsArrayListTest.register(runner);
        WeakKeyMapTest.register(runner);
        StatIndexTest.register(runner);
        CompactStatMapTest.register(runner);
        CompactStatMapTransformerTest.register(runner);
        CompatCoreTest.register(runner);
        CompatFaultTest.register(runner);
        CompatIntegrationTest.register(runner);
        CompatBatchLimitsTest.register(runner);
        CompatBatchPolicyTest.register(runner);
        CompatRenderIntegrationTest.register(runner);
        CompatParallelPolicyTest.register(runner);
        CtParallelCompatTest.register(runner);
        SoundStoreGuardTransformerTest.register(runner);
        SoundStoreGuardRegistrationTest.register(runner);
        MusicSpecGuardTransformerTest.register(runner);
        FrTessGuardTest.register(runner);
        W4SwitchSplitTest.register(runner);
        Ct095GuardTest.register(runner);
        BattleRenderGuidanceTest.register(runner);
        BattleModeFlowTest.register(runner);
        if (runner.finish() != 0) {
            System.exit(1);
        }
    }
}
