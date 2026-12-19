package perf.galaxy.fleet;

import com.fs.starfarer.loading.specs.HullVariantSpec;
import java.util.List;

/** Replaces HullVariantSpec.getAllMods() in CampaignFleet.advance with the cached campaign-advance list. */
public final class FleetHullModSupport {
    private FleetHullModSupport() {
    }

    public static List<?> getCampaignAdvanceMods(final HullVariantSpec variant) {
        if (variant instanceof HullVariantCampaignModsBridge) {
            return ((HullVariantCampaignModsBridge) variant).ssoptimizer$getCampaignAdvanceMods();
        }
        return variant.getAllMods();
    }
}
