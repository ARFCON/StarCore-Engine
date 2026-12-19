package perf.galaxy.index;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

/**
 * Unique-key entity index with O(1) exact and case-insensitive lookups.
 * Duplicate exact/folded keys are rejected so callers can fall back to the original path.
 * Main-thread only; not thread-safe.
 */
public final class EntityIdIndex<T> {
    private final Function<? super T, String> idOf;
    private final Map<String, T> exact = new HashMap<String, T>();
    private final Map<String, T> folded = new HashMap<String, T>();
    private final IdentityHashMap<T, String> memberKeys = new IdentityHashMap<T, String>();

    public EntityIdIndex(Function<? super T, String> idOf) {
        this.idOf = Objects.requireNonNull(idOf, "idOf");
    }

    /** Adds or updates an entity. Returns false if a different entity already owns a key. */
    public boolean put(T value) {
        Objects.requireNonNull(value, "value");
        String key = idOf.apply(value);
        String lower = lowerCase(key);
        boolean present = memberKeys.containsKey(value);
        if (present && Objects.equals(memberKeys.get(value), key)) {
            return true;
        }
        if (isDuplicate(key, lower, value)) {
            return false;
        }
        if (present) {
            remove(value);
        }
        exact.put(key, value);
        if (lower != null) {
            folded.put(lower, value);
        }
        memberKeys.put(value, key);
        return true;
    }

    public boolean remove(T value) {
        if (!memberKeys.containsKey(value)) {
            return false;
        }
        String key = memberKeys.remove(value);
        if (exact.get(key) == value) {
            exact.remove(key);
        }
        String lower = lowerCase(key);
        if (lower != null && folded.get(lower) == value) {
            folded.remove(lower);
        }
        return true;
    }

    public T getExact(String id) {
        return exact.get(id);
    }

    public T getCaseInsensitive(String id) {
        if (id == null) {
            return null;
        }
        return folded.get(id.toLowerCase(Locale.ROOT));
    }

    public boolean contains(T value) {
        return memberKeys.containsKey(value);
    }

    public int size() {
        return memberKeys.size();
    }

    public void clear() {
        exact.clear();
        folded.clear();
        memberKeys.clear();
    }

    /** Rebuilds from a source iteration. On duplicate keys the index is cleared and false is returned. */
    public boolean rebuild(Iterable<? extends T> values) {
        clear();
        for (T value : values) {
            if (!put(value)) {
                clear();
                return false;
            }
        }
        return true;
    }

    private boolean isDuplicate(String key, String lower, T value) {
        T existingExact = exact.get(key);
        if (existingExact != null && existingExact != value) {
            return true;
        }
        if (lower != null) {
            T existingFolded = folded.get(lower);
            if (existingFolded != null && existingFolded != value) {
                return true;
            }
        }
        return false;
    }

    private static String lowerCase(String key) {
        return key == null ? null : key.toLowerCase(Locale.ROOT);
    }
}
