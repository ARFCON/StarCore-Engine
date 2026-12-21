package perf.galaxy.fleet;

import com.fs.starfarer.api.combat.MutableStat;
import com.fs.starfarer.api.combat.ShipAPI;
import com.fs.starfarer.api.combat.StatBonus;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.combat.MutableShipStatsAPI;
import com.fs.starfarer.campaign.fleet.CampaignFleet;
import com.fs.starfarer.campaign.fleet.FleetData;
import com.fs.starfarer.campaign.fleet.MutableFleetStats;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import perf.galaxy.stat.StatMutationBridge;

/**
 * Runtime support for CampaignFleet.updateCounts caching (SSOptimizer CampaignFleetUpdateCountsMixin).
 * Per-fleet state lives in a weak map so no fields are added to CampaignFleet and garbage collection
 * stays safe. Hooks are installed by FleetCountsTransformer: tryReuseCounts at updateCounts HEAD,
 * computeProfile/computeStrength at the two StatBonus.computeEffective call sites, endUpdateCounts
 * before RETURN, and invalidate on readResolve/clone.
 */
public final class FleetCountsCacheSupport {

    private static final long SIGNATURE_SEED = 0x9E3779B97F4A7C15L;
    private static final Map<CampaignFleet, State> STATES =
            new WeakHashMap<CampaignFleet, State>();
    private static final ThreadLocal<CampaignFleet> CAPTURE_FLEET = new ThreadLocal<CampaignFleet>();

    private FleetCountsCacheSupport() {
    }

    private static final class State {
        boolean valid;
        int lastVersion = -1;
        int lastCount = -1;
        long lastSignature;
        boolean lastPlayer;
        float cachedBaseProfile;
        float cachedBaseStrength;
        ShipAPI.HullSize preLargest;
        boolean signatureUnavailable;
    }

    /** HEAD hook. Returns true when cached counts were applied and vanilla updateCounts must be skipped. */
    public static boolean tryReuseCounts(final CampaignFleet fleet) {
        if (fleet == null) {
            return false;
        }
        final FleetData data = fleet.getFleetData();
        if (data == null) {
            FleetCacheMetrics.countsCall(false);
            invalidateState(fleet);
            return false;
        }
        final List<? extends FleetMemberAPI> members = data.getMembersNoSync();
        final int version = data instanceof FleetMembershipVersionBridge bridge
                ? bridge.ssoptimizer$getMembershipVersion() : -1;
        final int count = members.size();
        final boolean player = fleet.isPlayerFleet();
        boolean unavailable = false;
        long signature = SIGNATURE_SEED;
        for (int i = 0; i < count; i++) {
            final FleetMemberAPI member = members.get(i);
            final MutableShipStatsAPI shipStats = member.getStats();
            final int profileGen = generation(shipStats.getSensorProfile());
            final int strengthGen = generation(shipStats.getSensorStrength());
            if (profileGen < 0 || strengthGen < 0) {
                unavailable = true;
            }
            final int flags = (member.isMothballed() ? 1 : 0)
                    | (player && member.getVariant() != null
                    && member.getVariant().hasTag("ship_unique_signature") ? 2 : 0);
            signature = signature * 31L + System.identityHashCode(member);
            signature = signature * 31L + profileGen;
            signature = signature * 31L + strengthGen;
            signature = signature * 31L + flags;
        }
        final State state = stateOf(fleet);
        synchronized (state) {
            if (!unavailable && state.valid && version >= 0
                    && state.lastVersion == version
                    && state.lastCount == count
                    && state.lastSignature == signature
                    && state.lastPlayer == player) {
                final MutableFleetStats stats = fleet.getStats();
                final float profile = stats.getSensorProfileMod().computeEffective(state.cachedBaseProfile);
                final float strength = stats.getSensorStrengthMod().computeEffective(state.cachedBaseStrength);
                final Boolean forceNoProfileUpdate = fleet.getForceNoSensorProfileUpdate();
                if (forceNoProfileUpdate == null || !forceNoProfileUpdate) {
                    fleet.setSensorProfile(profile);
                }
                fleet.setSensorStrength(strength);
                FleetCacheMetrics.countsCall(true);
                return true;
            }
            state.preLargest = fleet.getLargestShipSize();
            state.lastVersion = unavailable ? -1 : version;
            state.lastCount = count;
            state.lastSignature = signature;
            state.lastPlayer = player;
            state.signatureUnavailable = unavailable;
            state.valid = false;
            CAPTURE_FLEET.set(fleet);
            FleetCacheMetrics.countsCall(false);
            return false;
        }
    }

    /** Replacement for the first StatBonus.computeEffective call in updateCounts. */
    public static float computeProfile(final StatBonus bonus, final float base) {
        final CampaignFleet fleet = CAPTURE_FLEET.get();
        if (fleet != null) {
            final State state = stateOf(fleet);
            synchronized (state) {
                state.cachedBaseProfile = base;
            }
        }
        return bonus.computeEffective(base);
    }

    /** Replacement for the second StatBonus.computeEffective call in updateCounts. */
    public static float computeStrength(final StatBonus bonus, final float base) {
        final CampaignFleet fleet = CAPTURE_FLEET.get();
        if (fleet != null) {
            final State state = stateOf(fleet);
            synchronized (state) {
                state.cachedBaseStrength = base;
            }
        }
        return bonus.computeEffective(base);
    }

    /** RETURN hook. Marks the cache valid only when largestShipSize did not change this run. */
    public static void endUpdateCounts(final CampaignFleet fleet) {
        CAPTURE_FLEET.remove();
        if (fleet == null) {
            return;
        }
        final State state = stateOrNull(fleet);
        if (state == null) {
            return;
        }
        synchronized (state) {
            if (!state.signatureUnavailable
                    && state.lastVersion >= 0
                    && fleet.getLargestShipSize() == state.preLargest) {
                state.valid = true;
                FleetCacheMetrics.countsCompleted();
            }
        }
    }

    /** Cache invalidation hook (readResolve/clone). */
    public static void invalidate(final Object fleet) {
        if (fleet instanceof CampaignFleet) {
            invalidateState((CampaignFleet) fleet);
        }
    }

    public static void invalidateCountsCache(final CampaignFleet fleet) {
        invalidateState(fleet);
    }

    private static void invalidateState(final CampaignFleet fleet) {
        FleetCacheMetrics.countsInvalidated();
        synchronized (STATES) {
            STATES.remove(fleet);
        }
    }

    private static State stateOf(final CampaignFleet fleet) {
        synchronized (STATES) {
            State state = STATES.get(fleet);
            if (state == null) {
                state = new State();
                STATES.put(fleet, state);
            }
            return state;
        }
    }

    private static State stateOrNull(final CampaignFleet fleet) {
        synchronized (STATES) {
            return STATES.get(fleet);
        }
    }

    private static int generation(final MutableStat stat) {
        if (stat instanceof StatMutationBridge bridge) {
            return bridge.ssoptimizer$getMutationGeneration();
        }
        return -1;
    }
}
