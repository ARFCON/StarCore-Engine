package perf.galaxy.schedule;

/**
 * Array-backed due-time queue for dense, non-negative int ids.
 *
 * <p>Ordering is deterministic: due tick ascending, then id ascending. Scheduling an already
 * scheduled id replaces its old entry. Polling never mutates simulation state by itself.
 *
 * <p>Ids are expected to be dense stable ids assigned by the index layer. Ticks must be in
 * {@code [0, Integer.MAX_VALUE]}. The packed heap key is {@code (tick << 32) | id}.
 */
public final class DueQueue {
    private static final int INITIAL_CAPACITY = 16;
    private static final int NOT_SCHEDULED = 0;

    private long[] heap = new long[INITIAL_CAPACITY];
    private int size;
    private long[] keysById = new long[INITIAL_CAPACITY];
    private int[] positions = new int[INITIAL_CAPACITY];

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    public boolean isScheduled(int id) {
        validateId(id);
        return id < positions.length && positions[id] != NOT_SCHEDULED;
    }

    public long scheduledTick(int id) {
        validateId(id);
        if (id >= positions.length || positions[id] == NOT_SCHEDULED) {
            throw new IllegalStateException("id not scheduled: " + id);
        }
        return keysById[id] >>> 32;
    }

    public long peekTick() {
        requireNotEmpty();
        return heap[0] >>> 32;
    }

    public int peekId() {
        requireNotEmpty();
        return idOf(heap[0]);
    }

    public void schedule(int id, long tick) {
        long key = pack(tick, id);
        ensureIdCapacity(id);
        if (positions[id] != NOT_SCHEDULED) {
            removeAt(positions[id] - 1);
        }
        ensureHeapCapacity();
        int index = size;
        heap[index] = key;
        size++;
        keysById[id] = key;
        positions[id] = index + 1;
        siftUp(index);
    }

    public boolean cancel(int id) {
        validateId(id);
        if (id >= positions.length || positions[id] == NOT_SCHEDULED) {
            return false;
        }
        removeAt(positions[id] - 1);
        return true;
    }

    public int poll(long nowTick) {
        if (size == 0 || (heap[0] >>> 32) > nowTick) {
            return -1;
        }
        int id = idOf(heap[0]);
        removeAt(0);
        return id;
    }

    public int pollInto(long nowTick, int[] out, int max) {
        if (out == null || max <= 0) {
            return 0;
        }
        int limit = Math.min(max, out.length);
        int count = 0;
        while (count < limit) {
            int id = poll(nowTick);
            if (id < 0) {
                break;
            }
            out[count] = id;
            count++;
        }
        return count;
    }

    public void clear() {
        for (int i = 0; i < size; i++) {
            positions[idOf(heap[i])] = NOT_SCHEDULED;
            heap[i] = 0L;
        }
        size = 0;
    }

    private void removeAt(int index) {
        int removedId = idOf(heap[index]);
        size--;
        int lastIndex = size;
        if (index != lastIndex) {
            long moved = heap[lastIndex];
            heap[index] = moved;
            positions[idOf(moved)] = index + 1;
            if (index > 0 && Long.compare(moved, heap[(index - 1) >>> 1]) < 0) {
                siftUp(index);
            } else {
                siftDown(index);
            }
        }
        heap[lastIndex] = 0L;
        positions[removedId] = NOT_SCHEDULED;
    }

    private void siftUp(int index) {
        int current = index;
        while (current > 0) {
            int parent = (current - 1) >>> 1;
            if (Long.compare(heap[current], heap[parent]) >= 0) {
                break;
            }
            swap(current, parent);
            current = parent;
        }
    }

    private void siftDown(int index) {
        int current = index;
        while (true) {
            int left = (current << 1) + 1;
            if (left >= size) {
                return;
            }
            int smallest = left;
            int right = left + 1;
            if (right < size && Long.compare(heap[right], heap[left]) < 0) {
                smallest = right;
            }
            if (Long.compare(heap[smallest], heap[current]) >= 0) {
                return;
            }
            swap(current, smallest);
            current = smallest;
        }
    }

    private void swap(int first, int second) {
        long firstKey = heap[first];
        long secondKey = heap[second];
        heap[first] = secondKey;
        heap[second] = firstKey;
        positions[idOf(secondKey)] = first + 1;
        positions[idOf(firstKey)] = second + 1;
    }

    private void ensureIdCapacity(int id) {
        if (id < positions.length) {
            return;
        }
        int next = positions.length;
        while (next <= id) {
            int doubled = next << 1;
            if (doubled <= 0) {
                throw new IllegalArgumentException("id exceeds dense queue range: " + id);
            }
            next = doubled;
        }
        keysById = java.util.Arrays.copyOf(keysById, next);
        positions = java.util.Arrays.copyOf(positions, next);
    }

    private void ensureHeapCapacity() {
        if (size == heap.length) {
            heap = java.util.Arrays.copyOf(heap, heap.length << 1);
        }
    }

    private void requireNotEmpty() {
        if (size == 0) {
            throw new IllegalStateException("queue is empty");
        }
    }

    private static long pack(long tick, int id) {
        validateId(id);
        if (tick < 0L || tick > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("tick out of range: " + tick);
        }
        return (tick << 32) | (id & 0xffffffffL);
    }

    private static int idOf(long key) {
        return (int) key;
    }

    private static void validateId(int id) {
        if (id < 0) {
            throw new IllegalArgumentException("id must be non-negative: " + id);
        }
    }
}
