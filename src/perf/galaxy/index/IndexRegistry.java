package perf.galaxy.index;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Single registry for all Galaxy Kernel index structures (future extension point). */
public final class IndexRegistry {
    public static final class Entry {
        private final String id;
        private final String type;
        private final String purpose;
        private final String status;

        Entry(String id, String type, String purpose, String status) {
            this.id = id; this.type = type; this.purpose = purpose; this.status = status;
        }

        public String getId() { return id; }
        public String getType() { return type; }
        public String getPurpose() { return purpose; }
        public String getStatus() { return status; }
    }

    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<String, Entry>();

    static {
        register("entity-id", "LocationEntityMap", "BaseLocation id -> SectorEntityToken exact/folded lookup", "wired");
        register("campaign-entity-id", "CampaignEntityIdMap", "CampaignEngine global id mirror", "wired");
        register("star-system", "StarSystemIndex", "Star system name lookup", "wired");
        register("location-entity", "EntityLookup", "BaseLocation membership and hook bridge", "wired");
        register("tag", "TagIndex", "SectorEntityToken tag lookup", "wired");
        register("stat-key", "StatIndex", "MutableStat mod-key reverse index", "infrastructure");
        register("fast-contains", "FastContainsArrayList", "O(1) contains list", "infrastructure");
        register("weak-key", "WeakKeyMap", "Weak key identity map", "infrastructure");
    }

    private IndexRegistry() {
    }

    public static synchronized void register(String id, String type, String purpose, String status) {
        if (id == null || id.isEmpty() || type == null || type.isEmpty()) throw new IllegalArgumentException("id and type required");
        if (ENTRIES.containsKey(id)) throw new IllegalArgumentException("duplicate index id: " + id);
        ENTRIES.put(id, new Entry(id, type, purpose == null ? "" : purpose, status == null ? "unknown" : status));
    }

    public static synchronized Entry get(String id) {
        return ENTRIES.get(id);
    }

    public static synchronized List<Entry> snapshot() {
        return Collections.unmodifiableList(new ArrayList<Entry>(ENTRIES.values()));
    }

    public static synchronized int size() {
        return ENTRIES.size();
    }
}
