package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import com.fs.starfarer.api.combat.MutableStat;
import java.util.AbstractCollection;
import java.util.Iterator;
public final class CompactStatModViewValues extends AbstractCollection<MutableStat.StatMod> {
    private static final Object[] EMPTY_SNAPSHOT = new Object[0];
    private final CompactStatModHashMapView view;

    public CompactStatModViewValues(final CompactStatModHashMapView view) {
        this.view = view;
    }
        @Override
        public int size() {
            return view.size();
        }

        @Override
        public boolean contains(final Object o) {
            return view.containsValue(o);
        }

        @Override
        public void clear() {
            view.clear();
        }

        @Override
        public Iterator<MutableStat.StatMod> iterator() {
            final CompactStatModMap map = view.readSlot();
            final Object[] snap = map == null ? EMPTY_SNAPSHOT : map.snapshotEntries();
            return new Iterator<>() {
                private int index;
                private String lastKey;
                private boolean canRemove;

                @Override
                public boolean hasNext() {
                    return index < snap.length;
                }

                @Override
                public MutableStat.StatMod next() {
                    if (index >= snap.length) {
                        throw new java.util.NoSuchElementException();
                    }
                    lastKey = (String) snap[index];
                    final MutableStat.StatMod val = (MutableStat.StatMod) snap[index + 1];
                    index += 2;
                    canRemove = true;
                    return val;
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
