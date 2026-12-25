package perf.galaxy.fleet;

import com.fs.starfarer.api.campaign.CampaignFleetAPI;
import com.fs.starfarer.api.campaign.FleetEncounterContextPlugin;
import com.fs.starfarer.api.campaign.ai.CampaignFleetAIAPI.EncounterOption;
import com.fs.starfarer.api.campaign.FleetDataAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.api.util.TimeoutTrackerMap;
import com.fs.starfarer.campaign.fleet.CampaignFleet;

/**
 * Port of SSOptimizer TacticalModuleStrengthCacheMixin.pickEncounterOption: caches the encounter
 * option decision using the frame-TTL fleet strength cache. Falls back to the renamed vanilla
 * method whenever caching preconditions do not hold (context != null, battle active, or either
 * fleet is not a CampaignFleet strength bridge).
 */
public final class TacticalModuleStrengthCacheSupport {
    private static final String FLAG_AGGRESSIVE = "$cfai_makeAggressive";
    private static final String FLAG_HOLD_VS_STRONGER = "$cfai_holdVsStronger";
    private static final String FLAG_ALLOW_DISENGAGE = "$cfai_makeAllowDisengage";
    private static final float OPTION_CACHE_TIME = 0.3F;

    private TacticalModuleStrengthCacheSupport() {
    }

    public static EncounterOption pickEncounterOption(final TacticalModuleEncounterBridge self,
                                                      final FleetEncounterContextPlugin context,
                                                      final CampaignFleetAPI other,
                                                      final boolean pureCheck) {
        try {
            final CampaignFleet fleet = self.ssoptimizer$getTacticalFleet();
            if (isCacheEligible(context, fleet, other)) {
                return pickEncounterOptionCached(self, fleet, other, pureCheck);
            }
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("tactical", failure);
            invalidateCachesQuietly(self, other);
        }
        return self.ssoptimizer$pickEncounterOptionVanilla(context, other, pureCheck);
    }

    private static boolean isCacheEligible(final FleetEncounterContextPlugin context,
                                           final CampaignFleet fleet,
                                           final CampaignFleetAPI other) {
        if (context != null || other == null || fleet == null) {
            return false;
        }
        if (fleet.getBattle() != null || other.getBattle() != null) {
            return false;
        }
        return fleet instanceof FleetStrengthCacheBridge && other instanceof FleetStrengthCacheBridge;
    }

    private static EncounterOption pickEncounterOptionCached(final TacticalModuleEncounterBridge self,
                                                              final CampaignFleet fleet,
                                                              final CampaignFleetAPI other,
                                                              final boolean pureCheck) {
        final FleetStrengthCacheBridge ownBridge = (FleetStrengthCacheBridge) (Object) fleet;
        final FleetStrengthCacheBridge otherBridge = (FleetStrengthCacheBridge) (Object) other;
        final boolean isPlayer = Misc.isPlayerOrCombinedPlayerPrimary(other);
        boolean holdVsStronger = false;
        if (!pureCheck && isPlayer) {
            if (fleet.getMemoryWithoutUpdate().is(FLAG_AGGRESSIVE, true)
                    && !self.ssoptimizer$allNonPlayerShipsAreMothballed()) {
                return EncounterOption.ENGAGE;
            }
            if (fleet.getMemoryWithoutUpdate().is(FLAG_HOLD_VS_STRONGER, true)
                    && !self.ssoptimizer$allNonPlayerShipsAreMothballed()) {
                holdVsStronger = true;
            }
        }
        if (!pureCheck && Misc.isTrader(fleet) && Misc.isTrader(other)) {
            return EncounterOption.HOLD_VS_STRONGER;
        }
        final TimeoutTrackerMap<String, EncounterOption> optionCache = self.ssoptimizer$getEncounterOptionCache();
        final String otherId = other.getId();
        if (optionCache.contains(otherId) && !isPlayer) {
            final float dist = Misc.getDistance(fleet.getLocation(), other.getLocation())
                    + fleet.getRadius() + other.getRadius();
            if (dist > 300.0F && fleet.getContainingLocation() == other.getContainingLocation()) {
                return optionCache.getItem(otherId);
            }
        }
        if (self.ssoptimizer$allNonPlayerShipsAreCiv()) {
            final EncounterOption option = holdVsStronger
                    ? EncounterOption.HOLD_VS_STRONGER : EncounterOption.DISENGAGE;
            optionCache.add(otherId, option, OPTION_CACHE_TIME, OPTION_CACHE_TIME);
            return option;
        }
        final long frame = CampaignFrameClock.currentFrame();
        ownBridge.ssoptimizer$refreshOwnStrength(frame);
        otherBridge.ssoptimizer$refreshOtherStrength(frame);
        final float ownStrength = ownBridge.ssoptimizer$getCachedOwnStrength();
        final float lowCrStrength = ownBridge.ssoptimizer$getCachedLowCrStrength();
        final float ownFp = ownBridge.ssoptimizer$getCachedOwnFp();
        final boolean allCiv = ownBridge.ssoptimizer$isCachedAllCiv();
        final boolean allNoFighters = ownBridge.ssoptimizer$isCachedAllNoFighters();
        final float otherStrength = otherBridge.ssoptimizer$getCachedOtherStrength();
        final float otherFp = otherBridge.ssoptimizer$getCachedOtherFp();

        if (ownStrength > otherStrength * 1.25F
                && !allNoFighters
                && !allCiv
                && !fleet.getMemoryWithoutUpdate().is(FLAG_ALLOW_DISENGAGE, true)) {
            return cache(optionCache, otherId, EncounterOption.ENGAGE);
        }
        if (lowCrStrength > ownStrength * 0.4F
                && !allCiv
                && !allNoFighters
                && burnLevel(fleet) < burnLevel(other)) {
            return cache(optionCache, otherId, EncounterOption.HOLD_VS_STRONGER);
        }
        final String personalityId = fleet.getCommander().getPersonality().getId();
        final boolean reckless = "reckless".equals(personalityId);
        final boolean aggressive = "aggressive".equals(personalityId);
        float ratio = 0.5F;
        if (reckless) {
            ratio = 0.25F;
        }
        if (aggressive) {
            ratio = 0.33F;
        }
        if (ownStrength <= otherStrength * ratio || ownStrength <= 0.0F) {
            final EncounterOption option = holdVsStronger
                    ? EncounterOption.HOLD_VS_STRONGER : EncounterOption.DISENGAGE;
            return cache(optionCache, otherId, option);
        }
        ratio = 0.75F;
        if (ownStrength <= otherStrength * ratio || ownStrength <= 0.0F) {
            EncounterOption option = EncounterOption.HOLD;
            if (isPlayer && ownFp * 1.5F > otherFp && otherFp <= 50.0F) {
                option = EncounterOption.ENGAGE;
            }
            return cache(optionCache, otherId, option);
        }
        final boolean cautious = "cautious".equals(personalityId);
        final boolean timid = "timid".equals(personalityId);
        if (fleet.getFaction().getCustomBoolean("engageWhenEvenStrength")) {
            return cache(optionCache, otherId, EncounterOption.ENGAGE);
        }
        if ((aggressive || reckless) && !allNoFighters) {
            return cache(optionCache, otherId, EncounterOption.ENGAGE);
        }
        if ((timid || cautious) && fleet.getBattle() == null) {
            final EncounterOption option = holdVsStronger
                    ? EncounterOption.HOLD_VS_STRONGER : EncounterOption.DISENGAGE;
            return cache(optionCache, otherId, option);
        }
        return cache(optionCache, otherId, EncounterOption.HOLD);
    }

    private static void invalidateCachesQuietly(final TacticalModuleEncounterBridge self,
                                                final CampaignFleetAPI other) {
        invalidateBridgeQuietly(other);
        try {
            invalidateBridgeQuietly(self.ssoptimizer$getTacticalFleet());
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("tactical.invalidate", failure);
            // self access failed; there is no reachable cache to clear
        }
    }

    private static void invalidateBridgeQuietly(final Object candidate) {
        if (candidate instanceof FleetStrengthCacheBridge) {
            try {
                ((FleetStrengthCacheBridge) candidate).ssoptimizer$invalidateStrengthCache();
            } catch (RuntimeException | LinkageError failure) {
                FleetCacheMetrics.safeFailure("tactical.invalidate", failure);
                // best effort before falling back to the vanilla method
            }
        }
    }

    private static EncounterOption cache(final TimeoutTrackerMap<String, EncounterOption> optionCache,
                                         final String otherId, final EncounterOption option) {
        optionCache.add(otherId, option, OPTION_CACHE_TIME, OPTION_CACHE_TIME);
        return option;
    }

    private static float burnLevel(final CampaignFleetAPI fleet) {
        final FleetDataAPI data = fleet.getFleetData();
        return data == null ? 0.0F : data.getBurnLevel();
    }
}
