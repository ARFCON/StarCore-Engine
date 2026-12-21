package perf.galaxy.campaign;

/** 64-slot thread-local cache for StarSystem.getId() (baseName.toLowerCase()). */
public final class StarSystemIdCache {
    private static final int SLOTS = 64;
    private static final int MASK = SLOTS - 1;
    private static final ThreadLocal<Bucket> THREAD = new ThreadLocal<Bucket>() {
        @Override protected Bucket initialValue() { return new Bucket(); }
    };

    private StarSystemIdCache() { }

    private static final class Bucket {
        final Object[] owners = new Object[SLOTS];
        final String[] bases = new String[SLOTS];
        final String[] ids = new String[SLOTS];
    }

    public static String get(final Object system, final String base) {
        int hash = 31 * System.identityHashCode(system) + base.hashCode();
        int slot = (hash ^ (hash >>> 16)) & MASK;
        Bucket bucket = THREAD.get();
        if (bucket.owners[slot] == system) {
            String cachedBase = bucket.bases[slot];
            if (cachedBase == base || (cachedBase != null && cachedBase.equals(base))) return bucket.ids[slot];
        }
        String id = base.toLowerCase();
        bucket.owners[slot] = system; bucket.bases[slot] = base; bucket.ids[slot] = id;
        return id;
    }
}
