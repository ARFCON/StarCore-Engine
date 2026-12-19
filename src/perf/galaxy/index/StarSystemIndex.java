package perf.galaxy.index;

import com.fs.starfarer.api.campaign.StarSystemAPI;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import perf.galaxy.diag.ShadowLog;

/** Cached normalized-name index for CampaignEngine.getStarSystem(String). */
public final class StarSystemIndex {
    private static final boolean SHADOW = Boolean.getBoolean("starsector.galaxy.index.shadow");
    private static final LongAdder SHADOW_MISMATCHES = new LongAdder();
    private static volatile Snapshot cached;

    private StarSystemIndex() {
    }

    public static StarSystemAPI getStarSystem(List<?> systems, String id) {
        if (systems == null || id == null) {
            return null;
        }
        Snapshot snapshot = snapshotFor(systems);
        StarSystemAPI fast = snapshot.byKey.get(id.toLowerCase(Locale.ROOT));
        if (!SHADOW) {
            return fast;
        }
        StarSystemAPI reference = findLinear(systems, id);
        if (fast != reference) {
            SHADOW_MISMATCHES.increment();
            ShadowLog.mismatch("star-system", "id=" + id + " fast=" + fast
                    + " reference=" + reference);
            return reference;
        }
        return fast;
    }

    public static void invalidate() {
        cached = null;
    }

    public static long shadowMismatches() {
        return SHADOW_MISMATCHES.sum();
    }

    private static Snapshot snapshotFor(List<?> systems) {
        Snapshot snapshot = cached;
        if (snapshot != null && snapshot.source == systems && snapshot.size == systems.size()) {
            return snapshot;
        }
        snapshot = build(systems);
        cached = snapshot;
        return snapshot;
    }

    private static Snapshot build(List<?> systems) {
        int size = systems.size();
        Map<String, StarSystemAPI> byKey = new HashMap<String, StarSystemAPI>(Math.max(16, size * 2));
        for (Object item : systems) {
            if (!(item instanceof StarSystemAPI)) {
                continue;
            }
            StarSystemAPI system = (StarSystemAPI) item;
            String key = normalizedKey(system);
            if (key != null) {
                byKey.putIfAbsent(key.toLowerCase(Locale.ROOT), system);
            }
        }
        return new Snapshot(systems, size, byKey);
    }

    private static StarSystemAPI findLinear(List<?> systems, String id) {
        String wanted = id.toLowerCase(Locale.ROOT);
        for (Object item : systems) {
            if (!(item instanceof StarSystemAPI)) {
                continue;
            }
            StarSystemAPI system = (StarSystemAPI) item;
            String key = normalizedKey(system);
            if (key != null && key.toLowerCase(Locale.ROOT).equals(wanted)) {
                return system;
            }
        }
        return null;
    }

    private static String normalizedKey(StarSystemAPI system) {
        String uniqueId = system.getOptionalUniqueId();
        return uniqueId != null ? uniqueId : system.getBaseName();
    }

    private static final class Snapshot {
        private final List<?> source;
        private final int size;
        private final Map<String, StarSystemAPI> byKey;

        private Snapshot(List<?> source, int size, Map<String, StarSystemAPI> byKey) {
            this.source = source;
            this.size = size;
            this.byKey = byKey;
        }
    }
}
