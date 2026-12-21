package perf.galaxy.batch;

import java.util.ArrayDeque;
import java.util.List;

/** Splits all works of a stage into at most max(phaseCount, workers*2) single-phase slices. */
final class BatchPartition {
    private static final ThreadLocal<ArrayDeque<BatchSlice>> POOL = ThreadLocal.withInitial(ArrayDeque::new);
    private static final ThreadLocal<int[]> PARTS = ThreadLocal.withInitial(() -> new int[0]);
    private static final ThreadLocal<BatchSlice[]> ARRAY = ThreadLocal.withInitial(() -> new BatchSlice[0]);
    private static int lastCount;

    private BatchPartition() {
    }

    private static BatchSlice acquire(final BatchWork work, final int start, final int end) {
        ArrayDeque<BatchSlice> pool = POOL.get();
        BatchSlice slice = pool.pollLast();
        if (slice == null) return new BatchSlice(work, start, end);
        slice.reset(work, start, end);
        return slice;
    }

    static void recycle(final BatchSlice[] slices) {
        if (slices == null) return;
        ArrayDeque<BatchSlice> pool = POOL.get();
        for (int index = 0; index < slices.length; index++) {
            BatchSlice slice = slices[index];
            if (slice != null) { slice.clear(); pool.addLast(slice); slices[index] = null; }
        }
    }

    static BatchSlice[] partition(final List<BatchWork> works, final int total, final int workers) {
        int phases = works.size();
        int target = Math.min(total, Math.max(phases, workers * 2));
        int[] cachedParts = PARTS.get();
        if (cachedParts.length < phases) { cachedParts = new int[phases]; PARTS.set(cachedParts); }
        for (int index = 0; index < phases; index++) cachedParts[index] = 1;
        int remaining = target - phases;
        while (remaining > 0) {
            int best = largestSlice(works, cachedParts);
            if (best < 0) break;
            cachedParts[best]++;
            remaining--;
        }
        final int[] parts = cachedParts;
        BatchSlice[] slices = ARRAY.get();
        if (slices.length < target) { slices = new BatchSlice[target]; ARRAY.set(slices); }
        for (int index = 0; index < target; index++) slices[index] = null;
        lastCount = target;
        int cursor = 0;
        for (int index = 0; index < phases; index++) {
            cursor = split(works.get(index), parts[index], slices, cursor);
        }
        return slices;
    }

    static int lastCount() { return lastCount; }

    private static int split(final BatchWork work, final int partCount, final BatchSlice[] slices, final int cursor) {
        int count = work.size();
        int base = count / partCount;
        int extra = count % partCount;
        int start = 0;
        int at = cursor;
        for (int part = 0; part < partCount; part++) {
            int length = base + (part < extra ? 1 : 0);
            slices[at++] = acquire(work, start, start + length);
            start += length;
        }
        return at;
    }

    private static int largestSlice(final List<BatchWork> works, final int[] parts) {
        int best = -1;
        for (int index = 0; index < works.size(); index++) {
            int count = works.get(index).size();
            if (parts[index] >= count) {
                continue;
            }
            if (best < 0 || (long) count * parts[best] > (long) works.get(best).size() * parts[index]) {
                best = index;
            }
        }
        return best;
    }
}
