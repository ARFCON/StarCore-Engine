package perf.galaxy.campaign;

/** Direct-mapped per-thread cache for FactionManager.getFaction(String). */
public final class FactionLookupCache {
    private static final int SLOTS = 64;
    private static final int MASK = SLOTS - 1;
    private static final ThreadLocal<Bucket> THREAD = new ThreadLocal<Bucket>() {
        @Override protected Bucket initialValue() { return new Bucket(); }
    };

    private FactionLookupCache() { }

    private static final class Bucket {
        final Object[] owners = new Object[SLOTS];
        final String[] ids = new String[SLOTS];
        final Object[] values = new Object[SLOTS];
    }

    public static Object get(final Object manager, final String id) {
        if (manager == null || id == null) return null;
        Bucket bucket = THREAD.get();
        int slot = index(manager, id);
        if (bucket.owners[slot] != manager) return null;
        String cached = bucket.ids[slot];
        return (cached == id || (cached != null && cached.equals(id))) ? bucket.values[slot] : null;
    }

    public static void put(final Object manager, final String id, final Object faction) {
        if (manager == null || id == null || faction == null) return;
        Bucket bucket = THREAD.get();
        int slot = index(manager, id);
        bucket.owners[slot] = manager; bucket.ids[slot] = id; bucket.values[slot] = faction;
    }

    private static int index(final Object manager, final String id) {
        int hash = 31 * System.identityHashCode(manager) + id.hashCode();
        return (hash ^ (hash >>> 16)) & MASK;
    }
}
