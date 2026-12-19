package perf.galaxy.index;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.util.AbstractList;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.ListIterator;
import java.util.RandomAccess;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;

/**
 * ArrayList with an O(1) reference-counted {@link #contains(Object)} index.
 * <p>
 * Ported from SSOptimizer sso-util (MIT, Copyright (c) 2026 KasumiNova) and adapted
 * to Java 17 / the Galaxy Kernel package layout. Semantics match {@link ArrayList}:
 * {@code equals}/{@code hashCode}, duplicates, {@code null} elements and serialization
 * are preserved. Writes must be performed by a single thread or under external
 * synchronization; concurrent readers may call {@code contains} lock-free.
 * Sub-list and iterator mutations rebuild the count index instead of tracking each
 * element precisely, keeping the code small while preserving the same observable state.
 */
public final class FastContainsArrayList<E> extends ArrayList<E> {
    private static final long serialVersionUID = 1L;

    private transient volatile ConcurrentHashMap<Object, AtomicInteger> counts;
    private transient volatile int nullCount;
    private transient volatile int trackedSize;

    public FastContainsArrayList() {
        super();
        this.counts = new ConcurrentHashMap<Object, AtomicInteger>();
    }

    public FastContainsArrayList(final int initialCapacity) {
        super(initialCapacity);
        this.counts = new ConcurrentHashMap<Object, AtomicInteger>(Math.max(initialCapacity, 4));
    }

    public FastContainsArrayList(final Collection<? extends E> c) {
        super(c);
        this.counts = new ConcurrentHashMap<Object, AtomicInteger>(Math.max(size(), 4));
        rebuildCounts();
    }

    @Override
    public boolean contains(final Object o) {
        if (trackedSize == 0) {
            return false;
        }
        if (o == null) {
            return nullCount > 0;
        }
        final AtomicInteger count = counts.get(o);
        return count != null && count.get() > 0;
    }

    @Override
    public boolean add(final E e) {
        super.add(e);
        increment(e);
        return true;
    }

    @Override
    public void add(final int index, final E element) {
        super.add(index, element);
        increment(element);
    }

    @Override
    public boolean addAll(final Collection<? extends E> c) {
        final int before = size();
        final boolean changed = super.addAll(c);
        if (changed) {
            for (int i = before, end = size(); i < end; i++) {
                increment(get(i));
            }
        }
        return changed;
    }

    @Override
    public boolean addAll(final int index, final Collection<? extends E> c) {
        final int before = size();
        final boolean changed = super.addAll(index, c);
        if (changed) {
            final int added = size() - before;
            for (int i = index, end = index + added; i < end; i++) {
                increment(get(i));
            }
        }
        return changed;
    }

    @Override
    public E set(final int index, final E element) {
        final E prev = super.set(index, element);
        decrement(prev);
        increment(element);
        return prev;
    }

    @Override
    public E remove(final int index) {
        final E removed = super.remove(index);
        decrement(removed);
        return removed;
    }

    @Override
    public boolean remove(final Object o) {
        if (isEmpty() || !contains(o)) {
            return false;
        }
        final boolean removed = super.remove(o);
        if (removed) {
            decrement(o);
        }
        return removed;
    }

    @Override
    public void clear() {
        super.clear();
        trackedSize = 0;
        nullCount = 0;
        counts = new ConcurrentHashMap<Object, AtomicInteger>();
    }

    @Override
    protected void removeRange(final int fromIndex, final int toIndex) {
        try {
            super.removeRange(fromIndex, toIndex);
        } finally {
            rebuildCounts();
        }
    }

    @Override
    public boolean removeAll(final Collection<?> c) {
        final int prevModCount = modCount;
        try {
            return super.removeAll(c);
        } finally {
            if (modCount != prevModCount) {
                rebuildCounts();
            }
        }
    }

    @Override
    public boolean retainAll(final Collection<?> c) {
        final int prevModCount = modCount;
        try {
            return super.retainAll(c);
        } finally {
            if (modCount != prevModCount) {
                rebuildCounts();
            }
        }
    }

    @Override
    public boolean removeIf(final Predicate<? super E> filter) {
        final int prevModCount = modCount;
        try {
            return super.removeIf(filter);
        } finally {
            if (modCount != prevModCount) {
                rebuildCounts();
            }
        }
    }

    @Override
    public void replaceAll(final UnaryOperator<E> operator) {
        try {
            super.replaceAll(operator);
        } finally {
            rebuildCounts();
        }
    }

    @Override
    public List<E> subList(final int fromIndex, final int toIndex) {
        return new TrackedSubList(super.subList(fromIndex, toIndex));
    }

    @Override
    public FastContainsArrayList<E> clone() {
        return new FastContainsArrayList<E>(this);
    }

    private void increment(final Object item) {
        if (item == null) {
            nullCount++;
            trackedSize++;
            return;
        }
        final ConcurrentHashMap<Object, AtomicInteger> map = counts;
        final AtomicInteger existing = map.get(item);
        if (existing != null) {
            existing.incrementAndGet();
        } else {
            map.put(item, new AtomicInteger(1));
        }
        trackedSize++;
    }

    private void decrement(final Object item) {
        if (item == null) {
            if (nullCount > 0) {
                nullCount--;
            }
            if (trackedSize > 0) {
                trackedSize--;
            }
            return;
        }
        final ConcurrentHashMap<Object, AtomicInteger> map = counts;
        final AtomicInteger existing = map.get(item);
        if (existing != null && existing.decrementAndGet() <= 0) {
            map.remove(item, existing);
        }
        if (trackedSize > 0) {
            trackedSize--;
        }
    }

    private void rebuildCounts() {
        final int n = size();
        final ConcurrentHashMap<Object, AtomicInteger> rebuilt =
                new ConcurrentHashMap<Object, AtomicInteger>(Math.max(n, 4));
        int newNullCount = 0;
        for (int i = 0; i < n; i++) {
            final E item = get(i);
            if (item == null) {
                newNullCount++;
            } else {
                final AtomicInteger existing = rebuilt.get(item);
                if (existing != null) {
                    existing.incrementAndGet();
                } else {
                    rebuilt.put(item, new AtomicInteger(1));
                }
            }
        }
        counts = rebuilt;
        nullCount = newNullCount;
        trackedSize = n;
    }

    private void readObject(final ObjectInputStream in) throws IOException, ClassNotFoundException {
        in.defaultReadObject();
        rebuildCounts();
    }

    private final class TrackedListIterator implements ListIterator<E> {
        private final ListIterator<E> delegate;

        TrackedListIterator(final ListIterator<E> delegate) {
            this.delegate = delegate;
        }

        @Override
        public boolean hasNext() {
            return delegate.hasNext();
        }

        @Override
        public E next() {
            return delegate.next();
        }

        @Override
        public boolean hasPrevious() {
            return delegate.hasPrevious();
        }

        @Override
        public E previous() {
            return delegate.previous();
        }

        @Override
        public int nextIndex() {
            return delegate.nextIndex();
        }

        @Override
        public int previousIndex() {
            return delegate.previousIndex();
        }

        @Override
        public void remove() {
            delegate.remove();
            rebuildCounts();
        }

        @Override
        public void set(final E e) {
            delegate.set(e);
            rebuildCounts();
        }

        @Override
        public void add(final E e) {
            delegate.add(e);
            rebuildCounts();
        }
    }

    private final class TrackedSubList extends AbstractList<E> implements RandomAccess {
        private final List<E> delegate;

        TrackedSubList(final List<E> delegate) {
            this.delegate = delegate;
        }

        @Override
        public E get(final int index) {
            return delegate.get(index);
        }

        @Override
        public int size() {
            return delegate.size();
        }

        @Override
        public E set(final int index, final E element) {
            final E prev = delegate.set(index, element);
            rebuildCounts();
            return prev;
        }

        @Override
        public boolean add(final E e) {
            final boolean changed = delegate.add(e);
            if (changed) {
                rebuildCounts();
            }
            return changed;
        }

        @Override
        public void add(final int index, final E element) {
            delegate.add(index, element);
            rebuildCounts();
        }

        @Override
        public E remove(final int index) {
            final E removed = delegate.remove(index);
            rebuildCounts();
            return removed;
        }

        @Override
        public boolean remove(final Object o) {
            final boolean removed = delegate.remove(o);
            if (removed) {
                rebuildCounts();
            }
            return removed;
        }

        @Override
        public void clear() {
            if (!delegate.isEmpty()) {
                delegate.clear();
                rebuildCounts();
            }
        }

        @Override
        public boolean addAll(final Collection<? extends E> c) {
            final boolean changed = delegate.addAll(c);
            if (changed) {
                rebuildCounts();
            }
            return changed;
        }

        @Override
        public boolean addAll(final int index, final Collection<? extends E> c) {
            final boolean changed = delegate.addAll(index, c);
            if (changed) {
                rebuildCounts();
            }
            return changed;
        }

        @Override
        public boolean removeAll(final Collection<?> c) {
            final boolean changed = delegate.removeAll(c);
            if (changed) {
                rebuildCounts();
            }
            return changed;
        }

        @Override
        public boolean retainAll(final Collection<?> c) {
            final boolean changed = delegate.retainAll(c);
            if (changed) {
                rebuildCounts();
            }
            return changed;
        }

        @Override
        public boolean removeIf(final Predicate<? super E> filter) {
            final boolean changed = delegate.removeIf(filter);
            if (changed) {
                rebuildCounts();
            }
            return changed;
        }

        @Override
        public void replaceAll(final UnaryOperator<E> operator) {
            try {
                delegate.replaceAll(operator);
            } finally {
                rebuildCounts();
            }
        }

        @Override
        public Iterator<E> iterator() {
            return listIterator();
        }

        @Override
        public ListIterator<E> listIterator() {
            return new TrackedListIterator(delegate.listIterator());
        }

        @Override
        public ListIterator<E> listIterator(final int index) {
            return new TrackedListIterator(delegate.listIterator(index));
        }

        @Override
        public List<E> subList(final int fromIndex, final int toIndex) {
            return new TrackedSubList(delegate.subList(fromIndex, toIndex));
        }
    }
}
