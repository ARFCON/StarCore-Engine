package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import com.fs.starfarer.api.combat.MutableStat;
import java.util.AbstractCollection;
import java.util.AbstractSet;
import java.util.Collection;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.util.function.BiConsumer;

/** Collection views, iterators, equality and diagnostics split out of CompactStatModMap. */
final class CompactStatModMapViews {
    private CompactStatModMapViews() {
    }

    static void forEach(final CompactStatModMap map, final BiConsumer<? super String, ? super MutableStat.StatMod> action) {
        Objects.requireNonNull(action, "action");
        final int n = map.size;
        if (n == 0) {
            return;
        }
        if (n == 1) {
            action.accept(CompactStatModMap.unmaskNullKey(map.primary), (MutableStat.StatMod) map.singleValue);
            return;
        }
        if (map.primary instanceof Object[] arr) {
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                action.accept((String) arr[i], (MutableStat.StatMod) arr[i + 1]);
            }
            return;
        }
        map.asOverflowMap().forEach(action);
    }

    static Set<String> keySet(final CompactStatModMap map) {
        return new AbstractSet<>() {
            @Override
            public int size() {
                return map.size;
            }

            @Override
            public boolean contains(final Object o) {
                return map.containsKey(o);
            }

            @Override
            public boolean remove(final Object o) {
                final int before = map.size;
                map.remove(o);
                return map.size != before;
            }

            @Override
            public void clear() {
                map.clear();
            }

            @Override
            public Iterator<String> iterator() {
                return new KeyIterator(map);
            }
        };
    }

    static Collection<MutableStat.StatMod> values(final CompactStatModMap map) {
        return new AbstractCollection<>() {
            @Override
            public int size() {
                return map.size;
            }

            @Override
            public boolean contains(final Object o) {
                return map.containsValue(o);
            }

            @Override
            public void clear() {
                map.clear();
            }

            @Override
            public Iterator<MutableStat.StatMod> iterator() {
                return new ValueIterator(map);
            }
        };
    }

    static Set<Entry<String, MutableStat.StatMod>> entrySet(final CompactStatModMap map) {
        return new AbstractSet<>() {
            @Override
            public int size() {
                return map.size;
            }

            @Override
            public boolean contains(final Object o) {
                if (!(o instanceof Entry<?, ?> entry)) {
                    return false;
                }
                final Object k = entry.getKey();
                if (!map.containsKey(k)) {
                    return false;
                }
                return Objects.equals(map.get(k), entry.getValue());
            }

            @Override
            public boolean remove(final Object o) {
                if (!(o instanceof Entry<?, ?> entry)) {
                    return false;
                }
                final Object k = entry.getKey();
                if (!map.containsKey(k)) {
                    return false;
                }
                if (!Objects.equals(map.get(k), entry.getValue())) {
                    return false;
                }
                map.remove(k);
                return true;
            }

            @Override
            public void clear() {
                map.clear();
            }

            @Override
            public Iterator<Entry<String, MutableStat.StatMod>> iterator() {
                return new EntryIterator(map);
            }
        };
    }

    static boolean equals(final CompactStatModMap map, final Object obj) {
        if (obj == map) {
            return true;
        }
        if (!(obj instanceof Map<?, ?> other) || other.size() != map.size) {
            return false;
        }
        final int n = map.size;
        if (n == 0) {
            return true;
        }
        if (n == 1) {
            final String k = CompactStatModMap.unmaskNullKey(map.primary);
            final Object v = map.singleValue;
            if (v == null) {
                return other.get(k) == null && other.containsKey(k);
            }
            return v.equals(other.get(k));
        }
        if (map.primary instanceof Object[] arr) {
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                final Object k = arr[i];
                final Object v = arr[i + 1];
                if (v == null) {
                    if (!(other.get(k) == null && other.containsKey(k))) {
                        return false;
                    }
                } else if (!v.equals(other.get(k))) {
                    return false;
                }
            }
            return true;
        }
        return map.asOverflowMap().equals(other);
    }

    static int hashCode(final CompactStatModMap map) {
        final int n = map.size;
        if (n == 0) {
            return 0;
        }
        if (n == 1) {
            final String k = CompactStatModMap.unmaskNullKey(map.primary);
            return Objects.hashCode(k) ^ Objects.hashCode(map.singleValue);
        }
        if (map.primary instanceof Object[] arr) {
            int h = 0;
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                h += Objects.hashCode(arr[i]) ^ Objects.hashCode(arr[i + 1]);
            }
            return h;
        }
        return map.asOverflowMap().hashCode();
    }

    static String toString(final CompactStatModMap map) {
        final int n = map.size;
        if (n == 0) {
            return "{}";
        }
        if (n == 1) {
            return "{" + CompactStatModMap.unmaskNullKey(map.primary) + "=" + map.singleValue + "}";
        }
        if (map.primary instanceof Object[] arr) {
            final StringBuilder sb = new StringBuilder().append('{');
            for (int i = 0, limit = n << 1; i < limit; i += 2) {
                if (i > 0) {
                    sb.append(", ");
                }
                sb.append(arr[i]).append('=').append(arr[i + 1]);
            }
            return sb.append('}').toString();
        }
        return map.asOverflowMap().toString();
    }

    static boolean statModsEqual(final CompactStatModMap a, final CompactStatModMap b) {
        if (a == b) {
            return true;
        }
        final boolean aEmpty = a == null || a.isEmpty();
        final boolean bEmpty = b == null || b.isEmpty();
        if (aEmpty && bEmpty) {
            return true;
        }
        if (aEmpty || bEmpty) {
            return false;
        }
        final Object[] snapA = a.snapshotEntries();
        final Object[] snapB = b.snapshotEntries();
        if (snapA.length != snapB.length) {
            return false;
        }
        for (int i = 0; i < snapA.length; i += 2) {
            final String key = (String) snapA[i];
            final MutableStat.StatMod modA = (MutableStat.StatMod) snapA[i + 1];
            final int bIdx = findInSnapshot(snapB, key);
            if (bIdx < 0) {
                return false;
            }
            final MutableStat.StatMod modB = (MutableStat.StatMod) snapB[bIdx + 1];
            if (!statModValuesEqual(modA, modB)) {
                return false;
            }
        }
        return true;
    }

    static int findInSnapshot(final Object[] snap, final String key) {
        for (int i = 0; i < snap.length; i += 2) {
            if (CompactStatModMap.keyEquals((String) snap[i], key)) {
                return i;
            }
        }
        return -1;
    }

    static boolean statModValuesEqual(final MutableStat.StatMod a, final MutableStat.StatMod b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return Objects.equals(a.source, b.source)
                && Float.floatToIntBits(a.value) == Float.floatToIntBits(b.value);
    }

    private abstract static class BaseIterator<T> implements Iterator<T> {
        final CompactStatModMap map;
        private LinkedHashMap<String, MutableStat.StatMod> overflowMap;
        private Iterator<Entry<String, MutableStat.StatMod>> overflowIterator;
        private int cursor;
        private int lastReturned = -1;

        BaseIterator(final CompactStatModMap map) {
            this.map = map;
            if (map.size > 1 && !(map.primary instanceof Object[])) {
                this.overflowMap = map.asOverflowMap();
                this.overflowIterator = this.overflowMap.entrySet().iterator();
            } else {
                this.overflowMap = null;
                this.overflowIterator = null;
            }
        }

        @Override
        public boolean hasNext() {
            if (overflowIterator != null) {
                return overflowIterator.hasNext();
            }
            return cursor < map.size;
        }

        @Override
        public T next() {
            if (overflowIterator != null) {
                return fromOverflowEntry(overflowIterator.next());
            }
            if (cursor >= map.size) {
                throw new NoSuchElementException();
            }
            lastReturned = cursor++;
            return fromInlineIndex(lastReturned);
        }

        @Override
        public void remove() {
            if (overflowIterator != null) {
                overflowIterator.remove();
                final boolean hadMore = overflowIterator.hasNext();
                if (map.primary == overflowMap) {
                    map.syncAfterOverflowRemove(overflowMap);
                } else {
                    map.size = overflowMap.size();
                }
                if (map.size <= 1) {
                    overflowIterator = null;
                    overflowMap = null;
                    cursor = hadMore ? 0 : map.size;
                    lastReturned = -1;
                }
                return;
            }
            if (lastReturned < 0) {
                throw new IllegalStateException();
            }
            map.removeBySlotIndex(lastReturned);
            cursor = lastReturned;
            lastReturned = -1;
        }

        protected abstract T fromInlineIndex(int index);

        protected abstract T fromOverflowEntry(Entry<String, MutableStat.StatMod> entry);
    }

    private static final class KeyIterator extends BaseIterator<String> {
        KeyIterator(final CompactStatModMap map) {
            super(map);
        }

        @Override
        protected String fromInlineIndex(final int index) {
            return map.keyAt(index);
        }

        @Override
        protected String fromOverflowEntry(final Entry<String, MutableStat.StatMod> entry) {
            return entry.getKey();
        }
    }

    private static final class ValueIterator extends BaseIterator<MutableStat.StatMod> {
        ValueIterator(final CompactStatModMap map) {
            super(map);
        }

        @Override
        protected MutableStat.StatMod fromInlineIndex(final int index) {
            return map.valueAt(index);
        }

        @Override
        protected MutableStat.StatMod fromOverflowEntry(final Entry<String, MutableStat.StatMod> entry) {
            return entry.getValue();
        }
    }

    private static final class EntryIterator extends BaseIterator<Entry<String, MutableStat.StatMod>> {
        EntryIterator(final CompactStatModMap map) {
            super(map);
        }

        @Override
        protected Entry<String, MutableStat.StatMod> fromInlineIndex(final int index) {
            final String k = map.keyAt(index);
            return new Entry<>() {
                @Override
                public String getKey() {
                    return k;
                }

                @Override
                public MutableStat.StatMod getValue() {
                    return map.get(k);
                }

                @Override
                public MutableStat.StatMod setValue(final MutableStat.StatMod value) {
                    return map.put(k, value);
                }

                @Override
                public boolean equals(final Object o) {
                    if (!(o instanceof Entry<?, ?> other)) {
                        return false;
                    }
                    return Objects.equals(k, other.getKey()) && Objects.equals(getValue(), other.getValue());
                }

                @Override
                public int hashCode() {
                    return Objects.hashCode(k) ^ Objects.hashCode(getValue());
                }
            };
        }

        @Override
        protected Entry<String, MutableStat.StatMod> fromOverflowEntry(
                final Entry<String, MutableStat.StatMod> entry) {
            return entry;
        }
    }

}
