package perf.galaxy.campaign;

import com.fs.starfarer.campaign.CampaignEntity;
import com.fs.starfarer.campaign.CampaignTerrain;
import com.fs.starfarer.campaign.CustomCampaignEntity;
import com.fs.starfarer.campaign.fleet.CampaignFleet;
import perf.galaxy.test.TestRunner;

/** Regression guard for the campaign entry parallel fallback root cause (2026-12-26). */
public final class EntityParallelPolicyTest {
    private EntityParallelPolicyTest() {
    }

    public static void register(final TestRunner runner) {
        runner.run("parallel entity policy: terrain and fleet stay on main thread", EntityParallelPolicyTest::policy);
        runner.run("parallel entity policy: mod subclasses of excluded entity types stay on main thread", EntityParallelPolicyTest::subclasses);
    }

    private static void policy() {
        check(!AggressiveEntityBatch.isParallelCandidateType(CampaignTerrain.class),
                "campaign terrain (asteroid belt/field) must not run in parallel entity batch");
        check(!AggressiveEntityBatch.isParallelCandidateType(CampaignFleet.class),
                "campaign fleet is owned by AggressiveFleetBatch");
        check(!AggressiveEntityBatch.isParallelCandidateType(CustomCampaignEntity.class),
                "custom campaign entities (mod plugins/texture loads) stay on main thread");
        check(AggressiveEntityBatch.isParallelCandidateType(CampaignEntity.class),
                "plain campaign entities remain eligible");
        check(!AggressiveEntityBatch.isParallelCandidateType(null), "null class is not eligible");
    }

    private static void subclasses() {
        check(!AggressiveEntityBatch.isParallelCandidateType(ModCustomCampaignEntity.class),
                "mod subclass of CustomCampaignEntity must stay on main thread");
        check(!AggressiveEntityBatch.isParallelCandidateType(ModCampaignTerrain.class),
                "mod subclass of CampaignTerrain must stay on main thread");
        check(!AggressiveEntityBatch.isParallelCandidateType(ModCampaignFleet.class),
                "mod subclass of CampaignFleet must stay on main thread");
    }

    private static final class ModCustomCampaignEntity extends CustomCampaignEntity {
        ModCustomCampaignEntity() {
            super(null, null, null, null, 0f, 0f, 0f, null, null);
        }
    }

    private static final class ModCampaignTerrain extends CampaignTerrain {
        ModCampaignTerrain() {
            super(null, null);
        }
    }

    private static final class ModCampaignFleet extends CampaignFleet {
        ModCampaignFleet() {
            super();
        }
    }

    private static void check(final boolean condition, final String message) {
        if (!condition) throw new AssertionError(message);
    }
}
