package perf.galaxy.combat;

import java.util.Iterator;

/** Snapshot result iterator split out to keep CollisionGridBvh under 500 lines. */
final class CollisionGridSnapshotIterator implements Iterator<Object> {
    private final Object[] data;
    private final int size;
    private int cursor;

    CollisionGridSnapshotIterator(final Object[] data, final int size) {
        this.data = data;
        this.size = size;
    }

    @Override
    public boolean hasNext() { return cursor < size; }

    @Override
    public Object next() { return data[cursor++]; }

    @Override
    public void remove() { throw new UnsupportedOperationException(); }
}
