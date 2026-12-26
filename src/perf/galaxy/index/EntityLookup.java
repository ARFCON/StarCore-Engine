package perf.galaxy.index;

import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.campaign.BaseLocation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import perf.galaxy.diag.ShadowLog;

/** Runtime hooks and query helpers used by the BaseLocation index patch. */
public final class EntityLookup {
    private static final boolean SHADOW = Boolean.getBoolean("starsector.galaxy.index.shadow");
    private static final LongAdder SHADOW_MISMATCHES = new LongAdder();
    private static final int SNAPSHOT_ATTEMPTS = 16;

    private EntityLookup() {
    }

    public static LocationEntityMap buildIndex(BaseLocation location) {
        List<SectorEntityToken> all = snapshotEntities(location);
        if (all == null) all = new ArrayList<SectorEntityToken>();
        LocationEntityMap map = new LocationEntityMap(all.size());
        for (SectorEntityToken entity : all) {
            map.put(entity.getId(), entity);
        }
        return map;
    }

    public static boolean containsInLocation(LocationAPI location, Object entity) {
        if (entity == null || location == null) {
            return false;
        }
        // Same safe snapshot + BaseLocation monitor as legacy/stillContained/buildIndex.
        List<SectorEntityToken> snapshot = snapshotEntities(location);
        return snapshot != null && snapshot.contains(entity);
    }

    public static void onAdd(BaseLocation location, Map<String, SectorEntityToken> index, Object value) {
        TagIndex.invalidate(location);
        CampaignEntityIdMap.onAdd(value);
        if (!(index instanceof LocationEntityMap) || !(value instanceof SectorEntityToken)) {
            return;
        }
        SectorEntityToken entity = (SectorEntityToken) value;
        ((LocationEntityMap) index).put(entity.getId(), entity);
    }

    public static void onRemove(BaseLocation location, Map<String, SectorEntityToken> index, Object value) {
        TagIndex.invalidate(location);
        CampaignEntityIdMap.onRemove(value);
        if (!(index instanceof LocationEntityMap) || !(value instanceof SectorEntityToken)) {
            return;
        }
        ((LocationEntityMap) index).removeEntity((SectorEntityToken) value);
    }

    public static SectorEntityToken getEntityById(BaseLocation location,
                                                   Map<String, SectorEntityToken> index,
                                                   String id) {
        if (index instanceof LocationEntityMap) {
            LocationEntityMap map = (LocationEntityMap) index;
            boolean healthy;
            SectorEntityToken fast = null;
            synchronized (map) {
                healthy = map.isHealthy();
                if (healthy) fast = map.lookup(id);
            }
            if (healthy) {
                if (!SHADOW) return fast;
                return shadowCheck(location, map, id, fast);
            }
        }
        return legacy(location, index, id);
    }

    public static long shadowMismatches() {
        return SHADOW_MISMATCHES.sum();
    }

    private static SectorEntityToken shadowCheck(BaseLocation location, LocationEntityMap map,
                                                 String id, SectorEntityToken fast) {
        SectorEntityToken reference = legacy(location, map, id);
        if (fast != reference) {
            reportMismatch(id, fast, reference);
            return reference;
        }
        return fast;
    }

    private static void reportMismatch(String id, SectorEntityToken fast, SectorEntityToken reference) {
        SHADOW_MISMATCHES.increment();
        ShadowLog.mismatch("entity-id", "id=" + id + " fast=" + fast + " reference=" + reference);
    }

    private static SectorEntityToken legacy(BaseLocation location,
                                            Map<String, SectorEntityToken> index,
                                            String id) {
        SectorEntityToken candidate = null;
        if (index != null) {
            synchronized (index) {
                if (index.containsKey(id)) candidate = index.get(id);
            }
        }
        if (candidate != null && stillContained(candidate)) {
            return candidate;
        }
        if (location == null || id == null) {
            return null;
        }
        List<SectorEntityToken> entities = snapshotEntities(location);
        if (entities == null) {
            return null;
        }
        for (SectorEntityToken entity : entities) {
            String entityId = entity.getId();
            if (entityId != null && entityId.equalsIgnoreCase(id)) {
                return entity;
            }
        }
        return null;
    }

    private static boolean stillContained(SectorEntityToken candidate) {
        LocationAPI containing = candidate.getContainingLocation();
        if (containing == null) {
            return false;
        }
        List<SectorEntityToken> snapshot = snapshotEntities(containing);
        if (snapshot == null) {
            return false;
        }
        for (SectorEntityToken entity : snapshot) {
            if (candidate.equals(entity)) return true;
        }
        return false;
    }

    /** Copies the live location entity list safely; BaseLocation mutations hold its monitor. */
    static List<SectorEntityToken> snapshotEntities(final LocationAPI location) {
        if (location == null) return null;
        for (int attempt = 0; attempt < SNAPSHOT_ATTEMPTS; attempt++) {
            try {
                if (location instanceof BaseLocation) {
                    synchronized (location) {
                        return copyEntities(location);
                    }
                }
                return copyEntities(location);
            } catch (RuntimeException concurrentMutation) {
                Thread.yield();
            }
        }
        return null;
    }

    private static List<SectorEntityToken> copyEntities(final LocationAPI location) {
        List<SectorEntityToken> raw = location.getAllEntities();
        if (raw == null) return new ArrayList<SectorEntityToken>();
        Object[] data = raw.toArray();
        ArrayList<SectorEntityToken> copy = new ArrayList<SectorEntityToken>(data.length);
        for (int i = 0; i < data.length; i++) {
            Object item = data[i];
            if (item instanceof SectorEntityToken) copy.add((SectorEntityToken) item);
        }
        return copy;
    }
}
