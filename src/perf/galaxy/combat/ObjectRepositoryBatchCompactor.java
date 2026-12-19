/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * common/combat/ObjectRepositoryBatchCompactor.java.
 */
package perf.galaxy.combat;

import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;

/**
 * {@code ObjectRepository} batch-removal order-preserving compaction state machine.
 * While a batch is active, per-list removals are deferred and merged into one
 * in-place double-cursor pass per dirty list; owner-thread reads, re-adding a
 * pending object, and clearing flush synchronously to keep original list order.
 * Non-owner thread reads never mutate dirty state while a batch/compaction runs.
 */
public final class ObjectRepositoryBatchCompactor {
    private int batchDepth;
    private volatile Thread batchOwner;
    private HashSet<Object> pendingRemoved;
    private HashSet<Object> sparePendingRemoved;
    private IdentityHashMap<List<?>, Boolean> dirtyLists;

    public boolean isBatchActive() {
        return batchOwner == Thread.currentThread() && batchDepth > 0;
    }

    public int batchDepth() {
        return batchDepth;
    }

    public void beginBatchRemove() {
        final Thread current = Thread.currentThread();
        final Thread owner = batchOwner;
        if (owner == null) {
            batchOwner = current;
            batchDepth = 1;
            return;
        }
        if (owner != current) {
            throw new IllegalStateException("Batch remove already owned by thread: " + owner.getName());
        }
        batchDepth++;
    }

    public void endBatchRemove() {
        final Thread owner = batchOwner;
        if (owner == null || batchDepth <= 0) {
            return;
        }
        if (owner != Thread.currentThread()) {
            throw new IllegalStateException("Batch remove owned by another thread: " + owner.getName());
        }
        batchDepth--;
        if (batchDepth == 0) {
            try {
                compactAll();
            } finally {
                batchOwner = null;
            }
        }
    }

    public void deferRemove(final List<?> list, final Object obj) {
        if (batchOwner != Thread.currentThread() || batchDepth <= 0) {
            throw new IllegalStateException("deferRemove requires an active batch on the current thread");
        }
        if (pendingRemoved == null) {
            pendingRemoved = new HashSet<Object>(16);
        }
        if (dirtyLists == null) {
            dirtyLists = new IdentityHashMap<List<?>, Boolean>(16);
        }
        pendingRemoved.add(obj);
        dirtyLists.put(list, Boolean.TRUE);
    }

    public void beforeAdd(final Object obj) {
        if (batchOwner != Thread.currentThread()) {
            return;
        }
        if (pendingRemoved != null && !pendingRemoved.isEmpty() && pendingRemoved.contains(obj)) {
            compactAll();
        }
    }

    public void compactIfDirty(final List<?> list) {
        if (list == null || batchOwner != Thread.currentThread() || dirtyLists == null || dirtyLists.isEmpty()) {
            return;
        }
        if (dirtyLists.remove(list) != null) {
            final HashSet<Object> removed = pendingRemoved;
            compactList(list, removed);
            if (dirtyLists.isEmpty() && pendingRemoved == removed && removed != null) {
                removed.clear();
            }
        }
    }

    public void compactAll() {
        if (batchOwner != Thread.currentThread()) {
            return;
        }
        if (dirtyLists == null || dirtyLists.isEmpty()) {
            if (pendingRemoved != null) {
                pendingRemoved.clear();
            }
            return;
        }
        final Object[] snapshot = dirtyLists.keySet().toArray();
        dirtyLists.clear();
        final HashSet<Object> removed = pendingRemoved;
        pendingRemoved = sparePendingRemoved;
        sparePendingRemoved = null;
        try {
            for (int i = 0; i < snapshot.length; i++) {
                compactList((List<?>) snapshot[i], removed);
            }
        } finally {
            recycleRemoved(removed);
        }
    }

    public void onClear() {
        if (batchOwner != Thread.currentThread()) {
            return;
        }
        if (dirtyLists != null) {
            dirtyLists.clear();
        }
        if (pendingRemoved != null) {
            pendingRemoved.clear();
        }
    }

    public static void beforeAddIfPresent(final ObjectRepositoryBatchCompactor compactor, final Object obj) {
        if (compactor != null) {
            compactor.beforeAdd(obj);
        }
    }

    public static void compactIfDirtyIfPresent(final ObjectRepositoryBatchCompactor compactor,
                                               final List<?> list) {
        if (compactor != null) {
            compactor.compactIfDirty(list);
        }
    }

    public static void onClearIfPresent(final ObjectRepositoryBatchCompactor compactor) {
        if (compactor != null) {
            compactor.onClear();
        }
    }

    private void recycleRemoved(final HashSet<Object> removed) {
        if (removed != null) {
            removed.clear();
            if (sparePendingRemoved == null) {
                sparePendingRemoved = removed;
            }
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static void compactList(final List<?> list, final HashSet<Object> removed) {
        final int size = list.size();
        if (size == 0 || removed == null || removed.isEmpty()) {
            return;
        }
        final List raw = list;
        int write = 0;
        for (int read = 0; read < size; read++) {
            final Object item = raw.get(read);
            if (!removed.contains(item)) {
                if (write != read) {
                    raw.set(write, item);
                }
                write++;
            }
        }
        if (write < size) {
            raw.subList(write, size).clear();
        }
    }
}
