package perf.galaxy.stat;

import com.fs.starfarer.api.combat.MutableStat;
/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import java.util.AbstractSet;
import java.util.Iterator;
import java.util.Map.Entry;
import java.util.Objects;
public final class CompactStatModViewEntrySet extends AbstractSet<Entry<String, MutableStat.StatMod>> {
    private final CompactStatModHashMapView view;

    public CompactStatModViewEntrySet(final CompactStatModHashMapView view) {
        this.view = view;
    }
        @Override
        public int size() {
            return view.size();
        }

        @Override
        public boolean contains(final Object o) {
            if (!(o instanceof Entry<?, ?> entry)) {
                return false;
            }
            final Object key = entry.getKey();
            return view.containsKey(key)
                    && Objects.equals(view.get(key), entry.getValue());
        }

        @Override
        public boolean remove(final Object o) {
            if (!(o instanceof Entry<?, ?> entry)) {
                return false;
            }
            return view.remove(entry.getKey(), entry.getValue());
        }

        @Override
        public void clear() {
            view.clear();
        }

        @Override
        public Iterator<Entry<String, MutableStat.StatMod>> iterator() {
            final Iterator<String> it = view.snapshotKeys().iterator();
            return new Iterator<>() {
                private String lastKey;
                private boolean canRemove;

                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Override
                public Entry<String, MutableStat.StatMod> next() {
                    final String k = it.next();
                    lastKey = k;
                    canRemove = true;
                    return new Entry<>() {
                        @Override
                        public String getKey() {
                            return k;
                        }

                        @Override
                        public MutableStat.StatMod getValue() {
                            return view.get(k);
                        }

                        @Override
                        public MutableStat.StatMod setValue(final MutableStat.StatMod value) {
                            return view.put(k, value);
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
                public void remove() {
                    if (!canRemove) {
                        throw new IllegalStateException();
                    }
                    canRemove = false;
                    view.remove(lastKey);
                }
            };
        }
}
