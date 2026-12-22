package perf.galaxy.agent;

import perf.galaxy.api.FeatureIds;
import perf.galaxy.api.Verdict;
import perf.galaxy.compat.CompatRuntime;

/**
 * Frozen policy decision for registering one agent transformer. All checks happen on the agent's
 * premain thread; a host property flag is still checked separately by GalaxyAgent. A feature yield
 * or PatchPolicy opt-out suppresses only the named transformer and never enables anything.
 */
public final class CompatTransformerPolicy {
    public record Decision(boolean register, String reason) {
    }

    private static final Decision ALLOW = new Decision(true, "enabled");

    private CompatTransformerPolicy() {
    }

    public static Decision decide(String transformerId) {
        if (transformerId == null || transformerId.isEmpty()) return ALLOW;
        try {
            if (CompatRuntime.isTransformerDisabled(transformerId)) {
                return new Decision(false, "PATCH_POLICY_DISABLED");
            }
            String by = CompatRuntime.patchYielder(transformerId);
            if (by != null) {
                return new Decision(false, "YIELDED_TO_MOD:" + by);
            }
            String feature = featureFor(transformerId);
            if (feature != null && !CompatRuntime.isFeatureEnabled(feature)) {
                String yielder = CompatRuntime.yieldedBy(feature);
                return new Decision(false, yielder == null ? "FEATURE_DISABLED" : "YIELDED_TO_MOD:" + yielder);
            }
            Verdict hook = CompatRuntime.allowPatch(transformerId, null);
            if (hook == Verdict.DENY) return new Decision(false, "PATCH_HOOK_DENY");
            return ALLOW;
        } catch (Throwable failure) {
            // Fail-open: a compatibility-layer bug must not remove a working kernel transformer.
            return ALLOW;
        }
    }

    /** Feature that owns this transformer. Unknown transformers belong to the general agent surface. */
    public static String featureFor(String transformerId) {
        if (transformerId == null) return null;
        switch (transformerId) {
            case "GenirBatchTransformer":
                return FeatureIds.RENDER_GENIR_BATCH;
            case "RenderProbeTransformer":
            case "FrameProbeTransformer":
            case "ContrailRenderTransformer":
            case "ContrailScratchTransformer":
                return FeatureIds.RENDER_FRAME_PROBE;
            case "ManagerProbeTransformer":
                return FeatureIds.PROBE_MANAGER;
            case "MemoryAdvanceTransformer":
                return FeatureIds.AGENT_INSTRUMENT;
            case "MarketAdvanceProbeTransformer":
                // The market skip gate is a behaviour guard for aggressive market pre-advance;
                // yielding probe.manager must not remove it while aggressiveMarketParallel runs.
                return FeatureIds.CAMPAIGN_MARKET_PARALLEL;
            case "FrameBatchTransformer":
            case "FleetViewBatchTransformer":
            case "AggressiveFleetBatchTransformer":
            case "EntityLoopSkipTransformer":
            case "PeopleBatchTransformer":
            case "FactionBatchTransformer":
            case "ScriptBatchTransformer":
                return FeatureIds.CAMPAIGN_PARALLEL;
            case "MarketBatchTransformer":
            case "CommodityBatchTransformer":
            case "AggressiveMarketBatchTransformer":
                return FeatureIds.CAMPAIGN_MARKET_PARALLEL;
            default:
                return FeatureIds.AGENT_INSTRUMENT;
        }
    }
}
