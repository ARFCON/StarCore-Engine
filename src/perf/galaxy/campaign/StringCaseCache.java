package perf.galaxy.campaign;

/** 64-slot ThreadLocal direct-mapped cache for Misc.ucFirst(String). */
public final class StringCaseCache {
    private static final int SLOTS = 64;
    private static final int MASK = SLOTS - 1;
    private static final ThreadLocal<Bucket> UPPER = new ThreadLocal<Bucket>() {
        @Override protected Bucket initialValue() { return new Bucket(); }
    };
    private static final ThreadLocal<Bucket> LOWER = new ThreadLocal<Bucket>() {
        @Override protected Bucket initialValue() { return new Bucket(); }
    };

    private StringCaseCache() { }

    private static final class Bucket {
        final String[] keys = new String[SLOTS];
        final String[] values = new String[SLOTS];
    }

    public static String get(final String source) {
        if (source == null || source.isEmpty()) return null;
        Bucket bucket = UPPER.get();
        int slot = slotFor(source);
        String key = bucket.keys[slot];
        return (key == source || (key != null && key.equals(source))) ? bucket.values[slot] : null;
    }

    public static void put(final String source, final String value) {
        if (source == null || source.isEmpty() || value == null) return;
        Bucket bucket = UPPER.get();
        int slot = slotFor(source);
        bucket.keys[slot] = source; bucket.values[slot] = value;
    }

    public static String getLower(final String source) {
        if (source == null || source.isEmpty()) return null;
        Bucket bucket = LOWER.get();
        int slot = slotFor(source);
        String key = bucket.keys[slot];
        return (key == source || (key != null && key.equals(source))) ? bucket.values[slot] : null;
    }

    public static void putLower(final String source, final String value) {
        if (source == null || source.isEmpty() || value == null) return;
        Bucket bucket = LOWER.get();
        int slot = slotFor(source);
        bucket.keys[slot] = source; bucket.values[slot] = value;
    }

    private static int slotFor(final String source) {
        int hash = source.hashCode();
        return (hash ^ (hash >>> 16)) & MASK;
    }
}
