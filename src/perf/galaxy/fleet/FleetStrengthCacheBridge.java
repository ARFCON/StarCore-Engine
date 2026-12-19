package perf.galaxy.fleet;

import com.fs.starfarer.campaign.fleet.CampaignFleet;

/**
 * Strength cache bridge mixed into CampaignFleet by FleetStrengthTransformer (SSOptimizer
 * CampaignFleetStrengthCacheBridge). Default methods delegate to FleetStrengthCacheSupport,
 * so no methods have to be generated into the game class. Call-site consumers (for example the
 * TacticalModule encounter-option cache) can invoke these methods after an instanceof check.
 */
public interface FleetStrengthCacheBridge {
    default void ssoptimizer$refreshOwnStrength(final long frame) {
        FleetStrengthCacheSupport.refreshOwnStrength((CampaignFleet) this, frame);
    }

    default float ssoptimizer$getCachedOwnStrength() {
        return FleetStrengthCacheSupport.getCachedOwnStrength((CampaignFleet) this);
    }

    default float ssoptimizer$getCachedLowCrStrength() {
        return FleetStrengthCacheSupport.getCachedLowCrStrength((CampaignFleet) this);
    }

    default float ssoptimizer$getCachedOwnFp() {
        return FleetStrengthCacheSupport.getCachedOwnFp((CampaignFleet) this);
    }

    default boolean ssoptimizer$isCachedAllCiv() {
        return FleetStrengthCacheSupport.isCachedAllCiv((CampaignFleet) this);
    }

    default boolean ssoptimizer$isCachedAllNoFighters() {
        return FleetStrengthCacheSupport.isCachedAllNoFighters((CampaignFleet) this);
    }

    default void ssoptimizer$refreshOtherStrength(final long frame) {
        FleetStrengthCacheSupport.refreshOtherStrength((CampaignFleet) this, frame);
    }

    default float ssoptimizer$getCachedOtherStrength() {
        return FleetStrengthCacheSupport.getCachedOtherStrength((CampaignFleet) this);
    }

    default float ssoptimizer$getCachedOtherFp() {
        return FleetStrengthCacheSupport.getCachedOtherFp((CampaignFleet) this);
    }

    default void ssoptimizer$invalidateStrengthCache() {
        FleetStrengthCacheSupport.invalidateStrengthCache((CampaignFleet) this);
    }
}
