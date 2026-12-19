package perf.galaxy.fleet;

import com.fs.starfarer.api.impl.campaign.DModManager;
import com.fs.starfarer.api.loading.HullModSpecAPI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * Caches the campaign-advance hullmod list and dmod count per HullVariantSpec, invalidated
 * whenever the variant's hullmods mutate, on readResolve and on clone (SSOptimizer
 * HullVariantSpecCampaignModsMixin). State lives in a weak map to avoid adding fields.
 */
public final class HullVariantModsCacheSupport {
    private static final Map<HullVariantCampaignModsBridge, State> STATES =
            Collections.synchronizedMap(new WeakHashMap<HullVariantCampaignModsBridge, State>());

    private HullVariantModsCacheSupport() {
    }

    private static final class State {
        List<HullModSpecAPI> advanceMods;
        int advanceSize = -1;
        int dmodCount = -1;
        int dmodSize = -1;
    }

    public static List<HullModSpecAPI> getCampaignAdvanceMods(final HullVariantCampaignModsBridge bridge) {
        final LinkedHashSet<String> mods = bridge == null ? null : bridge.ssoptimizer$getHullModsRaw();
        if (mods == null || mods.isEmpty()) {
            return Collections.emptyList();
        }
        final int size = mods.size();
        final State state = stateOf(bridge);
        synchronized (state) {
            if (state.advanceMods != null && state.advanceSize == size) {
                return state.advanceMods;
            }
            List<HullModSpecAPI> active = null;
            for (final String modId : mods) {
                final HullModSpecAPI spec = DModManager.getMod(modId);
                if (spec != null && CampaignHookClassifier.hasShipCampaignAdvance(spec.getEffect())) {
                    if (active == null) {
                        active = new ArrayList<HullModSpecAPI>(2);
                    }
                    active.add(spec);
                }
            }
            final List<HullModSpecAPI> result = active == null
                    ? Collections.emptyList() : Collections.unmodifiableList(active);
            state.advanceMods = result;
            state.advanceSize = size;
            return result;
        }
    }

    public static int getDModCount(final HullVariantCampaignModsBridge bridge) {
        final LinkedHashSet<String> mods = bridge == null ? null : bridge.ssoptimizer$getHullModsRaw();
        if (mods == null || mods.isEmpty()) {
            return 0;
        }
        final int size = mods.size();
        final State state = stateOf(bridge);
        synchronized (state) {
            if (state.dmodCount >= 0 && state.dmodSize == size) {
                return state.dmodCount;
            }
            int count = 0;
            for (final String modId : mods) {
                final HullModSpecAPI spec = DModManager.getMod(modId);
                if (spec != null && spec.hasTag("dmod")) {
                    count++;
                }
            }
            state.dmodCount = count;
            state.dmodSize = size;
            return count;
        }
    }

    public static void invalidate(final Object variant) {
        if (variant instanceof HullVariantCampaignModsBridge) {
            synchronized (STATES) {
                STATES.remove(variant);
            }
        }
    }

    private static State stateOf(final HullVariantCampaignModsBridge bridge) {
        synchronized (STATES) {
            State state = STATES.get(bridge);
            if (state == null) {
                state = new State();
                STATES.put(bridge, state);
            }
            return state;
        }
    }
}
