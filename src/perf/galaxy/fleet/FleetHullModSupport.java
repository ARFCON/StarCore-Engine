package perf.galaxy.fleet;

import com.fs.starfarer.loading.specs.HullVariantSpec;
import java.util.Collections;
import java.util.List;

/** Replaces HullVariantSpec.getAllMods() in CampaignFleet.advance with the cached campaign-advance list. */
public final class FleetHullModSupport {
    private FleetHullModSupport() {
    }

    public static List<?> getCampaignAdvanceMods(final HullVariantSpec variant) {
        if (variant == null) {
            FleetCacheMetrics.safeUnavailable("hullmod.nullVariant");
            return Collections.emptyList();
        }
        if (variant instanceof HullVariantCampaignModsBridge) {
            try {
                final List<?> cached = ((HullVariantCampaignModsBridge) variant).ssoptimizer$getCampaignAdvanceMods();
                if (cached != null) {
                    return cached;
                }
                FleetCacheMetrics.safeUnavailable("hullmod.cacheNull");
            } catch (RuntimeException | LinkageError failure) {
                FleetCacheMetrics.safeFailure("hullmod.fallback", failure);
                // fail open to the vanilla list below
            }
        }
        try {
            final List<?> vanilla = variant.getAllMods();
            return vanilla == null ? Collections.emptyList() : vanilla;
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hullmod.vanilla", failure);
            FleetCacheMetrics.safeUnavailable("hullmod.vanilla");
            return Collections.emptyList();
        }
    }
}
