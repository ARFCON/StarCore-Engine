package perf.galaxy.campaign;

/** Direct-mapped per-thread cache for FactionManager.getRelation; relations are created once and mutated in place. */
public final class FactionRelationCache {
    private static final int SLOTS = 64;
    private static final int MASK = SLOTS - 1;
    private static final ThreadLocal<Bucket> THREAD = new ThreadLocal<Bucket>() {
        @Override protected Bucket initialValue() { return new Bucket(); }
    };

    private FactionRelationCache() { }

    private static final class Bucket {
        final Object[] owners = new Object[SLOTS];
        final String[] a = new String[SLOTS];
        final String[] b = new String[SLOTS];
        final Object[] relations = new Object[SLOTS];
    }

    public static Object get(final Object manager, final String a, final String b) {
        if (manager == null || a == null || b == null) return null;
        Bucket bucket = THREAD.get();
        int slot = index(manager, a, b);
        if (bucket.owners[slot] != manager) return null;
        String ca = bucket.a[slot];
        String cb = bucket.b[slot];
        if ((ca == a || (ca != null && ca.equals(a))) && (cb == b || (cb != null && cb.equals(b)))) {
            return bucket.relations[slot];
        }
        return null;
    }

    public static void put(final Object manager, final String a, final String b, final Object relation) {
        Bucket bucket = THREAD.get();
        int slot = index(manager, a, b);
        bucket.owners[slot] = manager;
        bucket.a[slot] = a; bucket.b[slot] = b; bucket.relations[slot] = relation;
    }

    private static int index(final Object manager, final String a, final String b) {
        int hash = System.identityHashCode(manager);
        hash = 31 * hash + a.hashCode();
        hash = 31 * hash + b.hashCode();
        return (hash ^ (hash >>> 16)) & MASK;
    }
}
