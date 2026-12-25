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
            new WeakHashMap<HullVariantCampaignModsBridge, State>();

    private HullVariantModsCacheSupport() {
    }

    private static final class State {
        List<HullModSpecAPI> advanceMods;
        int advanceSize = -1;
        long advanceHash;
        int dmodCount = -1;
        int dmodSize = -1;
        long dmodHash;
    }

    public static List<HullModSpecAPI> getCampaignAdvanceMods(final HullVariantCampaignModsBridge bridge) {
        final LinkedHashSet<String> mods;
        try {
            mods = bridge == null ? null : bridge.ssoptimizer$getHullModsRaw();
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hullmod.raw", failure);
            FleetCacheMetrics.safeUnavailable("hullmod.raw");
            return Collections.emptyList();
        }
        if (mods == null || mods.isEmpty()) {
            return Collections.emptyList();
        }
        final int size = mods.size();
        final long hash = contentFingerprint(mods);
        final State state = stateOf(bridge);
        synchronized (state) {
            if (state.advanceMods != null && state.advanceSize == size && state.advanceHash == hash) {
                return state.advanceMods;
            }
            List<HullModSpecAPI> active = null;
            boolean degraded = false;
            for (final String modId : mods) {
                if (modId == null) {
                    continue;
                }
                final HullModSpecAPI spec;
                try {
                    spec = DModManager.getMod(modId);
                } catch (RuntimeException | LinkageError failure) {
                    FleetCacheMetrics.safeFailure("hullmod.lookup", failure);
                    FleetCacheMetrics.safeUnavailable("hullmod.lookup");
                    degraded = true;
                    continue;
                }
                if (spec != null && hasCampaignHook(spec)) {
                    if (active == null) {
                        active = new ArrayList<HullModSpecAPI>(2);
                    }
                    active.add(spec);
                }
            }
            final List<HullModSpecAPI> result = active == null
                    ? Collections.emptyList() : Collections.unmodifiableList(active);
            if (!degraded) {
                state.advanceMods = result;
                state.advanceSize = size;
                state.advanceHash = hash;
            }
            return result;
        }
    }

    public static int getDModCount(final HullVariantCampaignModsBridge bridge) {
        final LinkedHashSet<String> mods;
        try {
            mods = bridge == null ? null : bridge.ssoptimizer$getHullModsRaw();
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hullmod.raw", failure);
            FleetCacheMetrics.safeUnavailable("hullmod.raw");
            return 0;
        }
        if (mods == null || mods.isEmpty()) {
            return 0;
        }
        final int size = mods.size();
        final long hash = contentFingerprint(mods);
        final State state = stateOf(bridge);
        synchronized (state) {
            if (state.dmodCount >= 0 && state.dmodSize == size && state.dmodHash == hash) {
                return state.dmodCount;
            }
            int count = 0;
            boolean degraded = false;
            for (final String modId : mods) {
                if (modId == null) {
                    continue;
                }
                final HullModSpecAPI spec;
                try {
                    spec = DModManager.getMod(modId);
                } catch (RuntimeException | LinkageError failure) {
                    FleetCacheMetrics.safeFailure("hullmod.lookup", failure);
                    FleetCacheMetrics.safeUnavailable("hullmod.lookup");
                    degraded = true;
                    continue;
                }
                if (spec != null && isDMod(spec)) {
                    count++;
                }
            }
            if (!degraded) {
                state.dmodCount = count;
                state.dmodSize = size;
                state.dmodHash = hash;
            }
            return count;
        }
    }

    private static boolean hasCampaignHook(final HullModSpecAPI spec) {
        try {
            return CampaignHookClassifier.hasShipCampaignAdvance(spec.getEffect());
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hullmod.classifier", failure);
            return true;
        }
    }

    private static boolean isDMod(final HullModSpecAPI spec) {
        try {
            return spec.hasTag("dmod");
        } catch (RuntimeException | LinkageError failure) {
            FleetCacheMetrics.safeFailure("hullmod.dmodTag", failure);
            FleetCacheMetrics.safeUnavailable("hullmod.dmodTag");
            return false;
        }
    }

    static long contentFingerprint(final LinkedHashSet<String> mods) {
        long hash = 0xcbf29ce484222325L;
        for (final String modId : mods) {
            if (modId != null) {
                for (int i = 0; i < modId.length(); i++) {
                    hash ^= modId.charAt(i);
                    hash *= 0x100000001b3L;
                }
            }
            hash ^= 0xffL;
            hash *= 0x100000001b3L;
        }
        return hash;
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
