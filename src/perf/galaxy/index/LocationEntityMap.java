package perf.galaxy.index;

import com.fs.starfarer.api.campaign.SectorEntityToken;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

/**
 * Exact-ID map stored in BaseLocation.idToEntity by the index patch.
 * HashMap semantics are preserved for direct Map callers; folded/member structures
 * serve the fast getEntityById path. Any duplicate or conflicting key marks the map
 * degraded so EntityLookup falls back to the original scan semantics.
 * All accessors are synchronized on this map: script and frame workers can query and
 * update the same location index concurrently without corrupting HashMap/cache state.
 */
public final class LocationEntityMap extends HashMap<String, SectorEntityToken> {
    private static final long serialVersionUID = 1L;

    private final transient Map<String, SectorEntityToken> folded = new HashMap<String, SectorEntityToken>();
    private final transient IdentityHashMap<SectorEntityToken, String> memberKeys =
            new IdentityHashMap<SectorEntityToken, String>();
    private static final int CACHE_SLOTS = 64;
    private final transient String[] cacheKeys = new String[CACHE_SLOTS];
    private final transient SectorEntityToken[] cacheValues = new SectorEntityToken[CACHE_SLOTS];
    private transient boolean cacheUsed;
    private boolean degraded;

    public LocationEntityMap(int initialCapacity) {
        super(initialCapacity);
    }

    @Override
    public synchronized SectorEntityToken put(String key, SectorEntityToken value) {
        Objects.requireNonNull(value, "value");
        trackMember(key, value);
        SectorEntityToken previous = super.put(key, value);
        if (previous != null && previous != value) {
            degraded = true;
        }
        trackFolded(key, value);
        clearLookupCache();
        return previous;
    }

    @Override
    public synchronized SectorEntityToken get(Object key) {
        return super.get(key);
    }

    @Override
    public synchronized boolean containsKey(Object key) {
        return super.containsKey(key);
    }

    @Override
    public synchronized SectorEntityToken remove(Object key) {
        SectorEntityToken previous = super.get(key);
        if (previous == null) {
            return null;
        }
        removeEntity(previous);
        return previous;
    }

    @Override
    public synchronized void putAll(Map<? extends String, ? extends SectorEntityToken> other) {
        if (other == null || other.isEmpty() || other == this) {
            return;
        }
        List<Map.Entry<? extends String, ? extends SectorEntityToken>> entries =
                new ArrayList<Map.Entry<? extends String, ? extends SectorEntityToken>>(other.entrySet());
        for (Map.Entry<? extends String, ? extends SectorEntityToken> entry : entries) {
            put(entry.getKey(), entry.getValue());
        }
    }

    @Override
    public synchronized int size() {
        return super.size();
    }

    @Override
    public synchronized boolean isEmpty() {
        return super.isEmpty();
    }

    @Override
    public synchronized boolean containsValue(Object value) {
        return super.containsValue(value);
    }

    public synchronized boolean removeEntity(SectorEntityToken entity) {
        if (!memberKeys.containsKey(entity)) {
            return false;
        }
        clearLookupCache();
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

    public synchronized SectorEntityToken lookup(String id) {
        if (id == null) return null;
        int hash = id.hashCode();
        int slot = (hash ^ (hash >>> 16)) & (CACHE_SLOTS - 1);
        String key = cacheKeys[slot];
        if (key == id || (key != null && key.equals(id))) return cacheValues[slot];
        SectorEntityToken value = super.get(id);
        if (value == null) value = findFold(id);
        cacheKeys[slot] = id; cacheValues[slot] = value;
        cacheUsed = true;
        return value;
    }

    private void clearLookupCache() {
        if (!cacheUsed) return;
        Arrays.fill(cacheKeys, null);
        Arrays.fill(cacheValues, null);
        cacheUsed = false;
    }

    public synchronized SectorEntityToken findFold(String id) {
        if (id == null) return null;
        SectorEntityToken hit = folded.get(id);
        if (hit != null || !hasUpper(id)) return hit;
        return folded.get(id.toLowerCase(Locale.ROOT));
    }

    private static boolean hasUpper(String value) {
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c >= 'A' && c <= 'Z') return true;
        }
        return false;
    }

    public synchronized boolean containsEntity(SectorEntityToken entity) {
        return memberKeys.containsKey(entity);
    }

    public synchronized boolean isHealthy() {
        return !degraded;
    }

    @Override
    public synchronized void clear() {
        super.clear();
        folded.clear();
        memberKeys.clear();
        clearLookupCache();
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
