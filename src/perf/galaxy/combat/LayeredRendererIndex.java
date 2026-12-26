/*
 * Adapted from SSOptimizer (MIT License, Copyright (c) 2026 KasumiNova)
 * common/combat/LayeredRendererIndex.java.
 */
package perf.galaxy.combat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

/**
 * Reverse object-to-layer index and batch-removal compaction state machine for
 * {@code LayeredRenderer}. Preserves each underlying {@code ArrayList}'s exact
 * insertion order and {@code equals} membership; {@code add} deduplication is O(1),
 * {@code remove} only touches layers that actually hold the item, and removals inside
 * a batch scope merge into one order-preserving compaction pass.
 */
public final class LayeredRendererIndex<T extends Enum<T>, E> {
    private final Class<T> layerEnumClass;
    private final HashMap<Object, EnumSet<T>> layersByItem = new HashMap<Object, EnumSet<T>>();

    private int batchDepth;
    private volatile Thread batchOwner;
    private HashSet<Object> pendingRemoved;
    private HashSet<Object> sparePendingRemoved;
    private EnumSet<T> dirtyLayers;
    private EnumSet<T> spareDirtyLayers;

    public LayeredRendererIndex(final Class<T> layerEnumClass) {
        this.layerEnumClass = layerEnumClass;
    }

    public synchronized void backfillFromLayers(final Map<T, List<E>> layers) {
        if (layers == null || layers.isEmpty()) {
            return;
        }
        for (final Map.Entry<T, List<E>> entry : layers.entrySet()) {
            final T layer = entry.getKey();
            final List<E> list = entry.getValue();
            if (layer == null || list == null || list.isEmpty()) {
                continue;
            }
            for (int i = 0, n = list.size(); i < n; i++) {
                presentFor(list.get(i)).add(layer);
            }
        }
    }

    public synchronized void add(final E item, final EnumSet<T> activeLayers, final Map<T, List<E>> layers) {
        if (activeLayers == null || activeLayers.isEmpty()) {
            return;
        }
        if (batchOwner == Thread.currentThread()
                && pendingRemoved != null && !pendingRemoved.isEmpty()
                && pendingRemoved.contains(item)) {
            compactDirtyLayers(layers);
        }
        EnumSet<T> present = layersByItem.get(item);
        for (final T layer : activeLayers) {
            if (present != null && present.contains(layer)) {
                continue;
            }
            listFor(layers, layer).add(item);
            if (present == null) {
                present = presentFor(item);
            }
            present.add(layer);
        }
    }

    public synchronized void remove(final E item, final Map<T, List<E>> layers) {
        final EnumSet<T> present = layersByItem.remove(item);
        if (present == null || present.isEmpty()) {
            return;
        }
        if (batchOwner == Thread.currentThread() && batchDepth > 0) {
            if (pendingRemoved == null) {
                pendingRemoved = new HashSet<Object>(16);
            }
            if (dirtyLayers == null) {
                dirtyLayers = EnumSet.noneOf(layerEnumClass);
            }
            pendingRemoved.add(item);
            dirtyLayers.addAll(present);
            return;
        }
        for (final T layer : present) {
            final List<E> list = layers.get(layer);
            if (list != null) {
                list.remove(item);
            }
        }
    }

    public synchronized void clearLayer(final T layer, final Map<T, List<E>> layers) {
        final boolean isOwner = batchOwner == Thread.currentThread();
        if (isOwner && dirtyLayers != null) {
            dirtyLayers.remove(layer);
        }
        final List<E> list = layers.get(layer);
        if (list != null && !list.isEmpty()) {
            detachLayer(list, layer);
            list.clear();
        }
        if (isOwner && dirtyLayers != null && dirtyLayers.isEmpty() && pendingRemoved != null) {
            pendingRemoved.clear();
        }
    }

    public synchronized void clearAll(final Map<T, List<E>> layers) {
        layersByItem.clear();
        if (batchOwner == Thread.currentThread()) {
            if (dirtyLayers != null) {
                dirtyLayers.clear();
            }
            if (pendingRemoved != null) {
                pendingRemoved.clear();
            }
        }
        for (final List<E> list : layers.values()) {
            if (list != null) {
                list.clear();
            }
        }
    }

    public synchronized void flushLayerIfDirty(final T layer, final Map<T, List<E>> layers) {
        if (batchOwner != Thread.currentThread() || dirtyLayers == null || dirtyLayers.isEmpty()) {
            return;
        }
        if (dirtyLayers.remove(layer)) {
            final List<E> list = layers.get(layer);
            final HashSet<Object> removed = pendingRemoved;
            if (list != null) {
                ObjectRepositoryBatchCompactor.compactList(list, removed);
            }
            if (dirtyLayers.isEmpty() && pendingRemoved == removed && removed != null) {
                removed.clear();
            }
        }
    }

    public synchronized void beginBatchRemove() {
        final Thread current = Thread.currentThread();
        final Thread owner = batchOwner;
        if (owner == null) {
            batchOwner = current;
            batchDepth = 1;
            return;
        }
        if (owner != current) {
            throw new IllegalStateException("LayeredRenderer batch remove already owned by thread: " + owner.getName());
        }
        batchDepth++;
    }

    public synchronized void endBatchRemove(final Map<T, List<E>> layers) {
        final Thread owner = batchOwner;
        if (owner == null || batchDepth <= 0) {
            return;
        }
        if (owner != Thread.currentThread()) {
            throw new IllegalStateException("LayeredRenderer batch remove owned by another thread: " + owner.getName());
        }
        batchDepth--;
        if (batchDepth == 0) {
            try {
                compactDirtyLayers(layers);
            } finally {
                batchOwner = null;
            }
        }
    }

    public synchronized void compactDirtyLayers(final Map<T, List<E>> layers) {
        if (batchOwner != Thread.currentThread()) {
            return;
        }
        if (dirtyLayers == null || dirtyLayers.isEmpty()) {
            if (pendingRemoved != null) {
                pendingRemoved.clear();
            }
            return;
        }
        final EnumSet<T> layersToCompact = dirtyLayers;
        dirtyLayers = spareDirtyLayers;
        spareDirtyLayers = null;
        final HashSet<Object> removed = pendingRemoved;
        pendingRemoved = sparePendingRemoved;
        sparePendingRemoved = null;
        try {
            for (final T layer : layersToCompact) {
                final List<E> list = layers.get(layer);
                if (list != null) {
                    ObjectRepositoryBatchCompactor.compactList(list, removed);
                }
            }
        } finally {
            recycle(layersToCompact, removed);
        }
    }

    public static <T extends Enum<T>, E> void flushLayerIfDirtyIfPresent(
            final LayeredRendererIndex<T, E> index, final T layer, final Map<T, List<E>> layers) {
        if (index != null) {
            index.flushLayerIfDirty(layer, layers);
        }
    }

    public static <T extends Enum<T>, E> void endBatchRemoveIfPresent(
            final LayeredRendererIndex<T, E> index, final Map<T, List<E>> layers) {
        if (index != null) {
            index.endBatchRemove(layers);
        }
    }

    synchronized int indexedItemCount() {
        return layersByItem.size();
    }

    private List<E> listFor(final Map<T, List<E>> layers, final T layer) {
        List<E> list = layers.get(layer);
        if (list == null) {
            list = new ArrayList<E>();
            layers.put(layer, list);
        }
        return list;
    }

    private EnumSet<T> presentFor(final E item) {
        EnumSet<T> present = layersByItem.get(item);
        if (present == null) {
            present = EnumSet.noneOf(layerEnumClass);
            layersByItem.put(item, present);
        }
        return present;
    }

    private void detachLayer(final List<E> list, final T layer) {
        for (int i = 0, n = list.size(); i < n; i++) {
            final EnumSet<T> present = layersByItem.get(list.get(i));
            if (present != null) {
                present.remove(layer);
                if (present.isEmpty()) {
                    layersByItem.remove(list.get(i));
                }
            }
        }
    }

    private void recycle(final EnumSet<T> layersToCompact, final HashSet<Object> removed) {
        layersToCompact.clear();
        if (spareDirtyLayers == null) {
            spareDirtyLayers = layersToCompact;
        }
        if (removed != null) {
            removed.clear();
            if (sparePendingRemoved == null) {
                sparePendingRemoved = removed;
            }
        }
    }
}
