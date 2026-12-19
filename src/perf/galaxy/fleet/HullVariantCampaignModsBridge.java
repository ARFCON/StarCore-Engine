package perf.galaxy.fleet;

import com.fs.starfarer.api.loading.HullModSpecAPI;
import java.util.LinkedHashSet;
import java.util.List;

/**
 * Bridge added to HullVariantSpec by FleetHullModTransformer (SSOptimizer HullVariantCampaignModsBridge).
 * The raw hullMods set accessor is generated into the game class; the caching methods are default
 * methods delegating to HullVariantModsCacheSupport.
 */
public interface HullVariantCampaignModsBridge {
    LinkedHashSet<String> ssoptimizer$getHullModsRaw();

    default List<HullModSpecAPI> ssoptimizer$getCampaignAdvanceMods() {
        return HullVariantModsCacheSupport.getCampaignAdvanceMods(this);
    }

    default int ssoptimizer$getDModCount() {
        return HullVariantModsCacheSupport.getDModCount(this);
    }

    default void ssoptimizer$invalidateCampaignAdvanceMods() {
        HullVariantModsCacheSupport.invalidate(this);
    }
}
