package perf.galaxy.index;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Exact-ID map stored in BaseLocation.idToEntity by the index patch.
 * HashMap semantics are preserved for direct Map callers; folded/member structures
 * serve the fast getEntityById path. Any duplicate or conflicting key marks the map
 * degraded so EntityLookup falls back to the original scan semantics.
 */
public final class LocationEntityMap extends HashMap<String, SectorEntityToken> {
    private static final long serialVersionUID = 1L;

    private final transient Map<String, SectorEntityToken> folded = new HashMap<String, SectorEntityToken>();
    private final transient IdentityHashMap<SectorEntityToken, String> memberKeys =
            new IdentityHashMap<SectorEntityToken, String>();
    private boolean degraded;

    public LocationEntityMap(int initialCapacity) {
        super(initialCapacity);
    }

    @Override
    public SectorEntityToken put(String key, SectorEntityToken value) {
        Objects.requireNonNull(value, "value");
        trackMember(key, value);
        SectorEntityToken previous = super.put(key, value);
        if (previous != null && previous != value) {
            degraded = true;
        }
        trackFolded(key, value);
        return previous;
    }

    public boolean removeEntity(SectorEntityToken entity) {
        if (!memberKeys.containsKey(entity)) {
            return false;
        }
        String key = memberKeys.remove(entity);
        if (super.get(key) == entity) {
            super.remove(key);
        }
        String lower = lowerCase(key);
        if (lower != null && folded.get(lower) == entity) {
            folded.remove(lower);
        }
        return true;
    }

    public SectorEntityToken findFold(String id) {
        return folded.get(id.toLowerCase(Locale.ROOT));
    }

    public boolean containsEntity(SectorEntityToken entity) {
        return memberKeys.containsKey(entity);
    }

    public boolean isHealthy() {
        return !degraded;
    }

    @Override
    public void clear() {
        super.clear();
        folded.clear();
        memberKeys.clear();
        degraded = false;
    }

    private void trackMember(String key, SectorEntityToken value) {
        if (memberKeys.containsKey(value)) {
            if (!Objects.equals(memberKeys.get(value), key)) {
                degraded = true;
                memberKeys.put(value, key);
            }
            return;
        }
        memberKeys.put(value, key);
    }

    private void trackFolded(String key, SectorEntityToken value) {
        String lower = lowerCase(key);
        if (lower == null) {
            return;
        }
        SectorEntityToken existing = folded.get(lower);
        if (existing == null) {
            folded.put(lower, value);
        } else if (existing != value) {
            degraded = true;
        }
    }

    private static String lowerCase(String key) {
        return key == null ? null : key.toLowerCase(Locale.ROOT);
    }
}
