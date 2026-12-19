package perf.galaxy.index;

import com.fs.starfarer.api.campaign.LocationAPI;
import com.fs.starfarer.api.campaign.SectorEntityToken;
import com.fs.starfarer.campaign.BaseLocation;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.LongAdder;
import perf.galaxy.diag.ShadowLog;

/** Runtime hooks and query helpers used by the BaseLocation index patch. */
public final class EntityLookup {
    private static final boolean SHADOW = Boolean.getBoolean("starsector.galaxy.index.shadow");
    private static final LongAdder SHADOW_MISMATCHES = new LongAdder();

    private EntityLookup() {
    }

    public static LocationEntityMap buildIndex(BaseLocation location) {
        List<SectorEntityToken> all = location.getAllEntities();
        LocationEntityMap map = new LocationEntityMap(all.size());
        for (SectorEntityToken entity : all) {
            map.put(entity.getId(), entity);
        }
        return map;
    }

    public static boolean containsInLocation(LocationAPI location, Object entity) {
        if (entity == null) {
            return false;
        }
        if (location instanceof BaseLocation) {
            return ((BaseLocation) location).getObjects().contains(entity);
        }
        return location != null && location.getAllEntities().contains(entity);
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
            if (map.isHealthy()) {
                SectorEntityToken fast = fastLookup(map, id);
                if (!SHADOW) {
                    return fast;
                }
                SectorEntityToken reference = legacy(location, map, id);
                if (fast != reference) {
                    reportMismatch(id, fast, reference);
                    return reference;
                }
                return fast;
            }
        }
        return legacy(location, index, id);
    }

    public static long shadowMismatches() {
        return SHADOW_MISMATCHES.sum();
    }

    private static SectorEntityToken fastLookup(LocationEntityMap map, String id) {
        SectorEntityToken exact = map.get(id);
        if (exact != null) {
            return exact;
        }
        return map.findFold(id);
    }

    private static void reportMismatch(String id, SectorEntityToken fast, SectorEntityToken reference) {
        SHADOW_MISMATCHES.increment();
        ShadowLog.mismatch("entity-id", "id=" + id + " fast=" + fast + " reference=" + reference);
    }

    private static SectorEntityToken legacy(BaseLocation location,
                                            Map<String, SectorEntityToken> index,
                                            String id) {
        if (index != null && index.containsKey(id)) {
            SectorEntityToken candidate = index.get(id);
            if (candidate != null && stillContained(candidate)) {
                return candidate;
            }
        }
        if (location == null) {
            return null;
        }
        String wanted = id.toLowerCase(Locale.ROOT);
        for (SectorEntityToken entity : location.getAllEntities()) {
            String entityId = entity.getId();
            if (entityId != null && entityId.toLowerCase(Locale.ROOT).equals(wanted)) {
                return entity;
            }
        }
        return null;
    }

    private static boolean stillContained(SectorEntityToken candidate) {
        LocationAPI containing = candidate.getContainingLocation();
        return containing != null && containing.getAllEntities().contains(candidate);
    }
}
