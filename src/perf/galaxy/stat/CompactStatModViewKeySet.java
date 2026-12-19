package perf.galaxy.stat;

/* Adapted from SSOptimizer (MIT, Copyright (c) 2026 KasumiNova); see LICENSE-SSOPTIMIZER-MIT.txt. */

import java.util.AbstractSet;
import java.util.Iterator;
public final class CompactStatModViewKeySet extends AbstractSet<String> {
    private final CompactStatModHashMapView view;

    public CompactStatModViewKeySet(final CompactStatModHashMapView view) {
        this.view = view;
    }
        @Override
        public int size() {
            return view.size();
        }

        @Override
        public boolean contains(final Object o) {
            return view.containsKey(o);
        }

        @Override
        public boolean remove(final Object o) {
            final int before = view.size();
            view.remove(o);
            return view.size() != before;
        }

        @Override
        public void clear() {
            view.clear();
        }

        @Override
        public Iterator<String> iterator() {
            final Iterator<String> it = view.snapshotKeys().iterator();
            return new Iterator<>() {
                private String lastKey;
                private boolean canRemove;

                @Override
                public boolean hasNext() {
                    return it.hasNext();
                }

                @Override
                public String next() {
                    lastKey = it.next();
                    canRemove = true;
                    return lastKey;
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
