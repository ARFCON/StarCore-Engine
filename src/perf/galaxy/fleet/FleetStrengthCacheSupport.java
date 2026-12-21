package perf.galaxy.fleet;

import com.fs.starfarer.api.SettingsAPI;
import com.fs.starfarer.api.Global;
import com.fs.starfarer.api.combat.CombatReadinessPlugin;
import com.fs.starfarer.api.fleet.FleetMemberAPI;
import com.fs.starfarer.api.util.Misc;
import com.fs.starfarer.campaign.fleet.CampaignFleet;
import com.fs.starfarer.campaign.fleet.FleetData;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Runtime support for the CampaignFleet strength cache (SSOptimizer CampaignFleetStrengthCacheMixin).
 * Own and other-fleet strengths are memoized for at most 12 frames for the same FleetData membership
 * version, never in battle and never for unversioned FleetData. State is held in a weak map keyed by
 * fleet identity, so readResolve/clone invalidation simply drops the entry.
 */
public final class FleetStrengthCacheSupport {
    private static final Map<CampaignFleet, State> STATES =
            new WeakHashMap<CampaignFleet, State>();

    private FleetStrengthCacheSupport() {
    }

    private static final class State {
        final FleetTtlCache own = new FleetTtlCache();
        final FleetTtlCache other = new FleetTtlCache();
        float cachedOwnStrength;
        float cachedLowCrStrength;
        float cachedOwnFp;
        boolean cachedAllCiv;
        boolean cachedAllNoFighters;
        float cachedOtherStrength;
        float cachedOtherFp;
    }

    public static void refreshOwnStrength(final CampaignFleet fleet, final long frame) {
        if (fleet == null) {
            return;
        }
        final FleetData data = fleet.getFleetData();
        final List<? extends FleetMemberAPI> members = data == null ? null : data.getMembersNoSync();
        final int version = data instanceof FleetMembershipVersionBridge bridge
                ? bridge.ssoptimizer$getMembershipVersion() : -1;
        final boolean cacheable = fleet.getBattle() == null && version >= 0;
        final State state = stateOf(fleet);
        synchronized (state) {
            if (state.own.isFresh(frame, version, cacheable)) {
                FleetCacheMetrics.ownStrengthCall(true);
                return;
            }
            FleetCacheMetrics.ownStrengthCall(false);
            float ownStrength = 0.0F;
            float lowCrStrength = 0.0F;
            float ownFp = 0.0F;
            boolean allCiv = true;
            boolean allNoFighters = true;
            if (members != null && !members.isEmpty()) {
                final SettingsAPI settings = Global.getSettings();
                final CombatReadinessPlugin crPlugin = settings == null ? null : settings.getCRPlugin();
                for (int i = 0, n = members.size(); i < n; i++) {
                    final FleetMemberAPI member = members.get(i);
                    if (!member.canBeDeployedForCombat()) {
                        continue;
                    }
                    if (!member.isCivilian()) {
                        allCiv = false;
                        ownFp += member.getFleetPointCost();
                    }
                    final float memberStrength = Misc.getMemberStrength(member, true, true, true);
                    ownStrength += memberStrength;
                    final float cr = member.getRepairTracker().getCR();
                    final float deployCost = member.getDeployCost();
                    if (crPlugin != null
                            && cr < deployCost + crPlugin.getCriticalMalfunctionThreshold(member.getStats())) {
                        lowCrStrength += memberStrength;
                    }
                    if (!member.isFighterWing() || cr > 0.1F) {
                        allNoFighters = false;
                    }
                }
            }
            state.cachedOwnStrength = ownStrength;
            state.cachedLowCrStrength = lowCrStrength;
            state.cachedOwnFp = ownFp;
            state.cachedAllCiv = allCiv;
            state.cachedAllNoFighters = allNoFighters;
            if (cacheable) {
                state.own.record(frame, version);
            } else {
                state.own.invalidate();
            }
        }
    }

    public static float getCachedOwnStrength(final CampaignFleet fleet) {
        final State state = fleet == null ? null : stateOrNull(fleet);
        if (state == null) {
            return 0.0F;
        }
        synchronized (state) {
            return state.cachedOwnStrength;
        }
    }

    public static float getCachedLowCrStrength(final CampaignFleet fleet) {
        final State state = fleet == null ? null : stateOrNull(fleet);
        if (state == null) {
            return 0.0F;
        }
        synchronized (state) {
            return state.cachedLowCrStrength;
        }
    }

    public static float getCachedOwnFp(final CampaignFleet fleet) {
        final State state = fleet == null ? null : stateOrNull(fleet);
        if (state == null) {
            return 0.0F;
        }
        synchronized (state) {
            return state.cachedOwnFp;
        }
    }

    public static boolean isCachedAllCiv(final CampaignFleet fleet) {
        final State state = fleet == null ? null : stateOrNull(fleet);
        if (state == null) {
            return false;
        }
        synchronized (state) {
            return state.cachedAllCiv;
        }
    }

    public static boolean isCachedAllNoFighters(final CampaignFleet fleet) {
        final State state = fleet == null ? null : stateOrNull(fleet);
        if (state == null) {
            return false;
        }
        synchronized (state) {
            return state.cachedAllNoFighters;
        }
    }

    public static void refreshOtherStrength(final CampaignFleet fleet, final long frame) {
        if (fleet == null) {
            return;
        }
        final FleetData data = fleet.getFleetData();
        final List<? extends FleetMemberAPI> members = data == null ? null : data.getMembers();
        final int version = data instanceof FleetMembershipVersionBridge bridge
                ? bridge.ssoptimizer$getMembershipVersion() : -1;
        final boolean cacheable = fleet.getBattle() == null && version >= 0;
        final State state = stateOf(fleet);
        synchronized (state) {
            if (state.other.isFresh(frame, version, cacheable)) {
                FleetCacheMetrics.otherStrengthCall(true);
                return;
            }
            FleetCacheMetrics.otherStrengthCall(false);
            float otherStrength = 0.0F;
            float otherFp = 0.0F;
            if (members != null && !members.isEmpty()) {
                for (int i = 0, n = members.size(); i < n; i++) {
                    final FleetMemberAPI member = members.get(i);
                    if (!member.canBeDeployedForCombat()) {
                        continue;
                    }
                    if (!member.isCivilian()) {
                        otherFp += member.getFleetPointCost();
                    }
                    otherStrength += Misc.getMemberStrength(member, true, true, false);
                }
            }
            state.cachedOtherStrength = otherStrength;
            state.cachedOtherFp = otherFp;
            if (cacheable) {
                state.other.record(frame, version);
            } else {
                state.other.invalidate();
            }
        }
    }

    public static float getCachedOtherStrength(final CampaignFleet fleet) {
        final State state = fleet == null ? null : stateOrNull(fleet);
        if (state == null) {
            return 0.0F;
        }
        synchronized (state) {
            return state.cachedOtherStrength;
        }
    }

    public static float getCachedOtherFp(final CampaignFleet fleet) {
        final State state = fleet == null ? null : stateOrNull(fleet);
        if (state == null) {
            return 0.0F;
        }
        synchronized (state) {
            return state.cachedOtherFp;
        }
    }

    public static void invalidateStrengthCache(final CampaignFleet fleet) {
        if (fleet == null) {
            return;
        }
        FleetCacheMetrics.strengthInvalidated();
        synchronized (STATES) {
            STATES.remove(fleet);
        }
    }

    public static void invalidate(final Object fleet) {
        if (fleet instanceof CampaignFleet) {
            invalidateStrengthCache((CampaignFleet) fleet);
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
}
