package perf.galaxy.fleet;

import com.fs.starfarer.api.combat.ShipVariantAPI;

/** HEAD hook support for DModManager.getNumDMods(ShipVariantAPI). */
public final class DModManagerCacheSupport {
    private DModManagerCacheSupport() {
    }

    public static boolean isCachedVariant(final ShipVariantAPI variant) {
        return variant instanceof HullVariantCampaignModsBridge;
    }

    public static int getCachedDModCount(final ShipVariantAPI variant) {
        if (variant instanceof HullVariantCampaignModsBridge) {
            return ((HullVariantCampaignModsBridge) variant).ssoptimizer$getDModCount();
        }
        return 0;
    }
}
