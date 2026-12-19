package perf.galaxy.fleet;

import com.fs.starfarer.campaign.fleet.CampaignFleet;
import com.fs.starfarer.campaign.fleet.CampaignFleetView;
import java.util.Collections;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Frame-scoped travel speed cache for CampaignFleetView.advance (SSOptimizer CampaignFleetView/
 * CampaignFleetMemberView travel speed call-site patch). One consistent fleet travel speed value
 * is reused for all member views advanced in the same view.advance call; outside advance the live
 * FleetData value is returned unchanged.
 */
public final class FleetTravelSpeedCacheSupport {
    private static final Map<CampaignFleetView, State> STATES =
            Collections.synchronizedMap(new WeakHashMap<CampaignFleetView, State>());

    private FleetTravelSpeedCacheSupport() {
    }

    private static final class State {
        boolean inAdvance;
        boolean hasFrameSpeed;
        float frameSpeed;
    }

    public static void beginAdvance(final CampaignFleetView view) {
        if (view == null) {
            return;
        }
        final State state = stateOf(view);
        synchronized (state) {
            state.inAdvance = true;
            state.hasFrameSpeed = false;
            state.frameSpeed = 0.0F;
        }
    }

    public static void endAdvance(final CampaignFleetView view) {
        if (view == null) {
            return;
        }
        final State state = stateOrNull(view);
        if (state != null) {
            synchronized (state) {
                state.inAdvance = false;
                state.hasFrameSpeed = false;
            }
        }
    }

    public static float getFrameTravelSpeed(final CampaignFleet fleet, final CampaignFleetView view) {
        if (fleet == null) {
            return 0.0F;
        }
        if (view == null) {
            return fleet.getTravelSpeed();
        }
        final State state = stateOrNull(view);
        if (state == null) {
            return fleet.getTravelSpeed();
        }
        synchronized (state) {
            if (!state.inAdvance) {
                return fleet.getTravelSpeed();
            }
            if (!state.hasFrameSpeed) {
                state.frameSpeed = fleet.getTravelSpeed();
                state.hasFrameSpeed = true;
            }
            return state.frameSpeed;
        }
    }

    private static State stateOf(final CampaignFleetView view) {
        synchronized (STATES) {
            State state = STATES.get(view);
            if (state == null) {
                state = new State();
                STATES.put(view, state);
            }
            return state;
        }
    }

    private static State stateOrNull(final CampaignFleetView view) {
        synchronized (STATES) {
            return STATES.get(view);
        }
    }
}
