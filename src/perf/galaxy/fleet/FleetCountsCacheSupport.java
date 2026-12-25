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
        boolean profileCaptured;
        boolean strengthCaptured;
    }

    static final class Signature {
        int count;
        long hash;
        boolean unavailable;
    }

    /** HEAD hook. Returns true when cached counts were applied and vanilla updateCounts must be skipped. */
    public static boolean tryReuseCounts(final CampaignFleet fleet) {
        clearCaptureQuietly();
        if (fleet == null) {
            return false;
        }
        boolean metricRecorded = false;
        try {
            final FleetData data = fleet.getFleetData();
            if (data == null) {
                metricRecorded = true;
                FleetCacheMetrics.countsCall(false);
                noteUnavailable("counts.data");
                invalidateState(fleet);
                return false;
            }
            final List<? extends FleetMemberAPI> members = data.getMembers();
            final int version = versionOf(data);
            final boolean player = fleet.isPlayerFleet();
            final Signature signature = scanSafely(members, player);
            final State state = stateOf(fleet);
            synchronized (state) {
                if (canReuse(state, signature, version, player) && applyCached(fleet, state)) {
                    FleetCacheMetrics.countsCall(true);
                    return true;
                }
                recordMiss(fleet, state, signature, version, player);
                metricRecorded = true;
                FleetCacheMetrics.countsCall(false);
                return false;
            }
        } catch (RuntimeException | LinkageError failure) {
            noteFailure("counts", failure);
            clearCaptureQuietly();
            invalidateState(fleet);
            if (!metricRecorded) {
                try {
                    FleetCacheMetrics.countsCall(false);
                } catch (RuntimeException | LinkageError ignored) {
                    noteFailure("counts.metrics", ignored);
                }
            }
            return false;
        }
    }

    private static int versionOf(final FleetData data) {
        return data instanceof FleetMembershipVersionBridge bridge
                ? bridge.ssoptimizer$getMembershipVersion() : -1;
    }

    static Signature scanSafely(final List<? extends FleetMemberAPI> members, final boolean player) {
        try {
            final Signature result = scan(members, player);
            if (result.unavailable) {
                noteUnavailable("counts.scan");
            }
            return result;
        } catch (RuntimeException | LinkageError failure) {
            noteFailure("counts.scan", failure);
            noteUnavailable("counts.scan");
            final Signature failed = new Signature();
            failed.count = members == null ? 0 : members.size();
            failed.unavailable = true;
            failed.hash = SIGNATURE_SEED;
            return failed;
        }
    }

    private static Signature scan(final List<? extends FleetMemberAPI> members, final boolean player) {
        final Signature signature = new Signature();
        signature.count = members == null ? 0 : members.size();
        if (members == null) {
            signature.unavailable = true;
        }
        long hash = SIGNATURE_SEED;
        for (int i = 0; i < signature.count; i++) {
            final FleetMemberAPI member = members.get(i);
            if (member == null) {
                signature.unavailable = true;
                continue;
            }
            final MutableShipStatsAPI shipStats = member.getStats();
            if (shipStats == null) {
                signature.unavailable = true;
                continue;
            }
            final MutableStat profileStat = shipStats.getSensorProfile();
            final MutableStat strengthStat = shipStats.getSensorStrength();
            if (profileStat == null || strengthStat == null) {
                signature.unavailable = true;
                continue;
            }
            final int profileGen = generation(profileStat);
            final int strengthGen = generation(strengthStat);
            if (profileGen < 0 || strengthGen < 0) {
                signature.unavailable = true;
            }
            final int flags = (member.isMothballed() ? 1 : 0)
                    | (player && member.getVariant() != null
                    && member.getVariant().hasTag("ship_unique_signature") ? 2 : 0);
            hash = hash * 31L + System.identityHashCode(member);
            hash = hash * 31L + profileGen;
            hash = hash * 31L + strengthGen;
            hash = hash * 31L + flags;
        }
        signature.hash = hash;
        return signature;
    }

    private static boolean canReuse(final State state, final Signature signature, final int version,
                                    final boolean player) {
        return !signature.unavailable && state.valid && version >= 0
                && state.lastVersion == version
                && state.lastCount == signature.count
                && state.lastSignature == signature.hash
                && state.lastPlayer == player;
    }

    private static boolean applyCached(final CampaignFleet fleet, final State state) {
        final MutableFleetStats stats = fleet.getStats();
        if (stats == null) {
            noteUnavailable("counts.hit");
            state.valid = false;
            return false;
        }
        final StatBonus profileMod = stats.getSensorProfileMod();
        final StatBonus strengthMod = stats.getSensorStrengthMod();
        if (profileMod == null || strengthMod == null) {
            noteUnavailable("counts.hit");
            state.valid = false;
            return false;
        }
        final float profile = profileMod.computeEffective(state.cachedBaseProfile);
        final float strength = strengthMod.computeEffective(state.cachedBaseStrength);
        final Boolean forceNoProfileUpdate = fleet.getForceNoSensorProfileUpdate();
        if (forceNoProfileUpdate == null || !forceNoProfileUpdate) {
            fleet.setSensorProfile(profile);
        }
        fleet.setSensorStrength(strength);
        return true;
    }

    private static void recordMiss(final CampaignFleet fleet, final State state, final Signature signature,
                                   final int version, final boolean player) {
        state.preLargest = fleet.getLargestShipSize();
        state.lastVersion = signature.unavailable ? -1 : version;
        state.lastCount = signature.count;
        state.lastSignature = signature.hash;
        state.lastPlayer = player;
        state.signatureUnavailable = signature.unavailable;
        state.valid = false;
        state.profileCaptured = false;
        state.strengthCaptured = false;
        if (!signature.unavailable) {
            CAPTURE_FLEET.set(fleet);
        }
    }

    /** Replacement for the first StatBonus.computeEffective call in updateCounts. */
    public static float computeProfile(final StatBonus bonus, final float base) {
        try {
            final CampaignFleet fleet = CAPTURE_FLEET.get();
            if (fleet != null) {
                final State state = stateOf(fleet);
                synchronized (state) {
                    state.cachedBaseProfile = base;
                    state.profileCaptured = true;
                }
            }
        } catch (Throwable failure) {
            noteFailure("counts.computeProfile", failure);
        }
        return bonus.computeEffective(base);
    }

    /** Replacement for the second StatBonus.computeEffective call in updateCounts. */
    public static float computeStrength(final StatBonus bonus, final float base) {
        try {
            final CampaignFleet fleet = CAPTURE_FLEET.get();
            if (fleet != null) {
                final State state = stateOf(fleet);
                synchronized (state) {
                    state.cachedBaseStrength = base;
                    state.strengthCaptured = true;
                }
            }
        } catch (Throwable failure) {
            noteFailure("counts.computeStrength", failure);
        }
        return bonus.computeEffective(base);
    }

    /** RETURN hook. Marks the cache valid only when largestShipSize did not change this run. */
    public static void endUpdateCounts(final CampaignFleet fleet) {
        try {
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
                        && state.profileCaptured
                        && state.strengthCaptured
                        && fleet.getLargestShipSize() == state.preLargest) {
                    state.valid = true;
                    FleetCacheMetrics.countsCompleted();
                }
            }
        } catch (Throwable failure) {
            noteFailure("counts.end", failure);
        } finally {
            clearCaptureQuietly();
        }
    }

    /** Cache invalidation hook (readResolve/clone). */
    public static void invalidate(final Object fleet) {
        try {
            if (fleet instanceof CampaignFleet) {
                invalidateState((CampaignFleet) fleet);
            }
        } catch (Throwable failure) {
            noteFailure("counts.invalidate", failure);
        }
    }

    public static void invalidateCountsCache(final CampaignFleet fleet) {
        try {
            invalidateState(fleet);
        } catch (Throwable failure) {
            noteFailure("counts.invalidate", failure);
        }
    }

    private static void invalidateState(final CampaignFleet fleet) {
        try {
            synchronized (STATES) {
                STATES.remove(fleet);
            }
        } catch (Throwable failure) {
            noteFailure("counts.invalidate", failure);
        }
        try {
            FleetCacheMetrics.countsInvalidated();
        } catch (RuntimeException | LinkageError failure) {
            noteFailure("counts.invalidate.metrics", failure);
        }
    }

    private static void noteFailure(final String site, final Throwable failure) {
        try {
            FleetCacheMetrics.recordFailure(site, failure);
        } catch (Throwable ignored) {
            // hook robustness: metrics must never escape
        }
    }

    private static void noteUnavailable(final String site) {
        try {
            FleetCacheMetrics.recordUnavailable(site);
        } catch (Throwable ignored) {
            // hook robustness: metrics must never escape
        }
    }

    private static void clearCaptureQuietly() {
        try {
            CAPTURE_FLEET.remove();
        } catch (Throwable ignored) {
            // hook robustness: stale capture cleanup must never escape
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
